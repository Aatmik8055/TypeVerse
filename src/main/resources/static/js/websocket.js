/**
 * Centralized WebSocket Connection Manager for TypeVerse
 * 
 * Responsibilities:
 * 1. Single application-wide WebSocket manager responsible for connection lifecycle.
 * 2. Establishes the connection after successful authentication.
 * 3. Maintains the same connection while navigating between lobby, waiting room, racing, and home screens.
 * 4. Maintains a single shared connection state: CONNECTED, RECONNECTING, or DISCONNECTED.
 * 5. Allows the UI header (and any other components) to be passive subscribers to this shared state.
 * 6. Implements centralized reconnection with controlled retry intervals.
 * 7. Restores required room subscriptions upon reconnection without duplicate subscriptions.
 * 8. Prevents duplicate WebSocket instances and duplicate event listeners.
 * 9. Closes connection only on logout or explicit application shutdown.
 * 10. Ensures room membership and race synchronization remain intact across reconnects.
 */

const ConnectionState = Object.freeze({
    CONNECTED: 'CONNECTED',
    RECONNECTING: 'RECONNECTING',
    DISCONNECTED: 'DISCONNECTED'
});

class WebSocketConnectionManager {
    constructor() {
        this.socket = null;
        this.state = ConnectionState.DISCONNECTED;
        this.listeners = new Map();
        this.stateSubscribers = new Set();
        this.pingInterval = null;
        this.intentionalClose = false;
        this.reconnectTimer = null;
        this.reconnectAttempts = 0;
        this.retryIntervals = [1000, 2000, 3000, 5000, 8000, 10000];

        // Active credentials & room subscription state
        this.authToken = null;
        this.roomSubscription = null; // { roomCode, token, playerId }
    }

    /**
     * Current shared connection state.
     * @returns {'CONNECTED'|'RECONNECTING'|'DISCONNECTED'}
     */
    getState() {
        return this.state;
    }

    /**
     * Subscribe passively to connection state changes.
     * Fires immediately with the current state upon subscription.
     * @param {function(string): void} callback 
     */
    onStateChange(callback) {
        if (typeof callback === 'function') {
            this.stateSubscribers.add(callback);
            try {
                callback(this.state);
            } catch (e) {
                console.error('[WebSocketManager] Error in initial state subscriber callback:', e);
            }
        }
    }

    /**
     * Unsubscribe a state callback.
     * @param {function(string): void} callback 
     */
    offStateChange(callback) {
        this.stateSubscribers.delete(callback);
    }

    /**
     * Internal transition for connection state.
     */
    _setState(newState) {
        if (this.state !== newState) {
            console.log(`[WebSocketManager] State change: ${this.state} -> ${newState}`);
            this.state = newState;
            this.stateSubscribers.forEach(cb => {
                try {
                    cb(newState);
                } catch (e) {
                    console.error('[WebSocketManager] Error in state subscriber:', e);
                }
            });
            this.emit('connectionChange', {
                connected: newState === ConnectionState.CONNECTED,
                state: newState
            });
        }
    }

    /**
     * Establishes or ensures the application-wide connection using the authenticated user's JWT.
     * @param {string} token 
     */
    connectWithAuth(token) {
        if (!token) return;
        this.authToken = token;
        this.intentionalClose = false;

        // If socket is already OPEN or in the process of connecting with same auth, reuse
        if (this.socket) {
            if (this.socket.readyState === WebSocket.OPEN) {
                this._setState(ConnectionState.CONNECTED);
                return;
            }
            if (this.socket.readyState === WebSocket.CONNECTING) {
                return;
            }
        }

        this._openSocket();
    }

    /**
     * Subscribes to room events on the shared connection.
     * If the socket is already OPEN, sends SUBSCRIBE_ROOM immediately without reconnecting.
     * If the socket is not yet open, establishes it with room parameters.
     * @param {string} roomCode 
     * @param {string} token 
     * @param {string} [playerId] 
     */
    subscribeRoom(roomCode, token, playerId) {
        if (!roomCode) return;
        const codeUpper = roomCode.toUpperCase().trim();
        this.roomSubscription = {
            roomCode: codeUpper,
            token: token || this.authToken,
            playerId: playerId || null
        };
        this.intentionalClose = false;

        if (this.socket && this.socket.readyState === WebSocket.OPEN) {
            console.log(`[WebSocketManager] Active socket found. Sending SUBSCRIBE_ROOM for ${codeUpper}`);
            this.send({
                event: 'SUBSCRIBE_ROOM',
                roomCode: codeUpper,
                token: this.roomSubscription.token,
                playerId: this.roomSubscription.playerId
            });
        } else {
            console.log(`[WebSocketManager] Opening socket with room subscription for ${codeUpper}`);
            this._openSocket();
        }
    }

    /**
     * Unsubscribes from active room events without closing the application-wide WebSocket.
     */
    unsubscribeRoom() {
        if (this.roomSubscription) {
            const codeUpper = this.roomSubscription.roomCode;
            this.roomSubscription = null;
            if (this.socket && this.socket.readyState === WebSocket.OPEN) {
                console.log(`[WebSocketManager] Unsubscribing from room ${codeUpper} (retaining socket)`);
                this.send({
                    event: 'UNSUBSCRIBE_ROOM',
                    roomCode: codeUpper
                });
            }
        }
    }

    /**
     * Backward-compatible connect method.
     */
    connect(roomCode, token) {
        if (roomCode) {
            this.subscribeRoom(roomCode, token);
        } else if (token) {
            this.connectWithAuth(token);
        }
    }

    /**
     * Constructs the target WebSocket URL with appropriate auth/room query parameters.
     */
    _buildWsUrl() {
        const token = (this.roomSubscription && this.roomSubscription.token) || this.authToken || '';
        const roomCode = (this.roomSubscription && this.roomSubscription.roomCode) || '';

        let baseUrl;
        if (typeof CONFIG !== 'undefined' && CONFIG.WS_BASE_URL) {
            baseUrl = CONFIG.WS_BASE_URL;
        } else {
            const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
            baseUrl = `${protocol}//${window.location.host}/ws/race`;
        }

        if (window.location.protocol === 'https:' && baseUrl.startsWith('ws://')) {
            baseUrl = baseUrl.replace(/^ws:\/\//i, 'wss://');
        }

        const params = new URLSearchParams();
        if (token) params.set('token', token);
        if (roomCode) params.set('roomCode', roomCode);

        const query = params.toString();
        return query ? `${baseUrl}?${query}` : baseUrl;
    }

    /**
     * Opens a single WebSocket instance.
     */
    _openSocket() {
        if (this.reconnectTimer) {
            clearTimeout(this.reconnectTimer);
            this.reconnectTimer = null;
        }

        // Clean up previous socket if existing
        if (this.socket) {
            try {
                this.socket.onopen = null;
                this.socket.onmessage = null;
                this.socket.onclose = null;
                this.socket.onerror = null;
                this.socket.close();
            } catch (e) {}
            this.socket = null;
        }

        const wsUrl = this._buildWsUrl();
        console.log('[WebSocketManager] Connecting to WebSocket:', wsUrl);

        try {
            this.socket = new WebSocket(wsUrl);
        } catch (err) {
            console.error('[WebSocketManager] Error constructing WebSocket:', err);
            this._scheduleReconnect();
            return;
        }

        this.socket.onopen = () => {
            console.log('[WebSocketManager] Connected successfully');
            this.reconnectAttempts = 0;
            this._setState(ConnectionState.CONNECTED);

            // Heartbeat ping every 10s
            if (this.pingInterval) clearInterval(this.pingInterval);
            this.pingInterval = setInterval(() => {
                if (this.socket && this.socket.readyState === WebSocket.OPEN) {
                    this.socket.send(JSON.stringify({ event: 'PING' }));
                }
            }, 10000);

            // Restore room subscription if active
            if (this.roomSubscription && this.roomSubscription.roomCode) {
                console.log(`[WebSocketManager] Restoring room subscription for ${this.roomSubscription.roomCode}`);
                this.send({
                    event: 'SUBSCRIBE_ROOM',
                    roomCode: this.roomSubscription.roomCode,
                    token: this.roomSubscription.token,
                    playerId: this.roomSubscription.playerId
                });
            }
        };

        this.socket.onmessage = (event) => {
            try {
                const data = JSON.parse(event.data);
                if (data.event === 'PONG') {
                    return;
                }
                if (data.event) {
                    this.emit(data.event, data);
                }
            } catch (err) {
                console.error('[WebSocketManager] Failed to parse message:', event.data, err);
            }
        };

        this.socket.onclose = (ev) => {
            console.warn('[WebSocketManager] Connection closed:', ev.code, ev.reason);
            if (this.pingInterval) {
                clearInterval(this.pingInterval);
                this.pingInterval = null;
            }

            if (this.intentionalClose) {
                this._setState(ConnectionState.DISCONNECTED);
                return;
            }

            // Centralized automatic reconnection
            this._scheduleReconnect();
        };

        this.socket.onerror = (err) => {
            console.error('[WebSocketManager] Socket error encountered:', err);
            if (!this.intentionalClose) {
                this._scheduleReconnect();
            }
        };
    }

    /**
     * Centralized reconnection logic with controlled retry intervals.
     */
    _scheduleReconnect() {
        if (this.intentionalClose) {
            this._setState(ConnectionState.DISCONNECTED);
            return;
        }

        this._setState(ConnectionState.RECONNECTING);

        if (this.reconnectTimer) {
            clearTimeout(this.reconnectTimer);
            this.reconnectTimer = null;
        }

        const delay = this.retryIntervals[Math.min(this.reconnectAttempts, this.retryIntervals.length - 1)];
        this.reconnectAttempts++;

        console.log(`[WebSocketManager] Reconnecting in ${delay}ms (attempt #${this.reconnectAttempts})...`);
        this.reconnectTimer = setTimeout(() => {
            if (!this.intentionalClose) {
                this._openSocket();
            }
        }, delay);
    }

    /**
     * Send payload if socket is OPEN.
     */
    send(message) {
        if (this.socket && this.socket.readyState === WebSocket.OPEN) {
            this.socket.send(JSON.stringify(message));
        } else {
            console.warn('[WebSocketManager] Dropped outgoing message; socket is not open:', message);
        }
    }

    /**
     * Sends typing progress during a race.
     */
    sendTypingInput(raceId, sequence, value, action = 'CHARACTER') {
        this.send({
            event: 'TYPING_INPUT',
            raceId: raceId,
            sequence: sequence,
            action: action,
            value: value
        });
    }

    /**
     * Registers an event listener, preventing duplicate listener registration.
     */
    on(event, callback) {
        if (!this.listeners.has(event)) {
            this.listeners.set(event, []);
        }
        const list = this.listeners.get(event);
        if (!list.includes(callback)) {
            list.push(callback);
        }
    }

    /**
     * Unregisters an event listener.
     */
    off(event, callback) {
        if (this.listeners.has(event)) {
            const filtered = this.listeners.get(event).filter(cb => cb !== callback);
            this.listeners.set(event, filtered);
        }
    }

    /**
     * Emits event to all registered listeners.
     */
    emit(event, data) {
        if (this.listeners.has(event)) {
            this.listeners.get(event).forEach(cb => {
                try {
                    cb(data);
                } catch (e) {
                    console.error(`[WebSocketManager] Error in listener for event '${event}':`, e);
                }
            });
        }
    }

    /**
     * Completely shuts down the WebSocket connection (on logout or explicit close).
     */
    disconnect() {
        console.log('[WebSocketManager] Closing connection completely.');
        this.intentionalClose = true;
        this.authToken = null;
        this.roomSubscription = null;
        this.reconnectAttempts = 0;

        if (this.reconnectTimer) {
            clearTimeout(this.reconnectTimer);
            this.reconnectTimer = null;
        }
        if (this.pingInterval) {
            clearInterval(this.pingInterval);
            this.pingInterval = null;
        }
        if (this.socket) {
            try {
                this.socket.onopen = null;
                this.socket.onmessage = null;
                this.socket.onclose = null;
                this.socket.onerror = null;
                this.socket.close();
            } catch (e) {}
            this.socket = null;
        }
        this._setState(ConnectionState.DISCONNECTED);
    }
}

// Global singletons for backward compatibility and centralized management
const raceWs = new WebSocketConnectionManager();
const wsManager = raceWs;

if (typeof window !== 'undefined') {
    window.raceWs = raceWs;
    window.wsManager = wsManager;
    window.ConnectionState = ConnectionState;
}
