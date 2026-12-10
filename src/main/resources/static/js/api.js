/**
 * REST API Client for TypeVerse
 */
const Api = {
    getBaseUrl() {
        return (typeof CONFIG !== 'undefined' && CONFIG.API_BASE_URL) ? CONFIG.API_BASE_URL : '';
    },

    getHeaders(extraHeaders = {}) {
        const headers = {
            'Content-Type': 'application/json',
            'ngrok-skip-browser-warning': 'true',
            ...extraHeaders
        };
        if (typeof AppState !== 'undefined' && AppState.authToken) {
            headers['Authorization'] = `Bearer ${AppState.authToken}`;
        }
        return headers;
    },

    formatNetworkError(endpoint, originalErr) {
        const target = this.getBaseUrl() || window.location.origin;
        const errDetail = originalErr && originalErr.message ? ` (${originalErr.message})` : '';
        console.error(`[API Network Error] ${endpoint} -> ${target}${endpoint}:`, originalErr);
        return new Error(`Unable to connect to the server at ${target}${errDetail}. Please ensure the backend application is running.`);
    },

    // Authentication Endpoints
    async register(username, email, password) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/auth/register`, {
                method: 'POST',
                headers: this.getHeaders(),
                body: JSON.stringify({ username, email, password })
            });
        } catch (netErr) {
            throw this.formatNetworkError('/api/auth/register', netErr);
        }

        let data = {};
        const text = await response.text();
        try {
            data = text ? JSON.parse(text) : {};
        } catch (e) {
            data = { message: text || response.statusText };
        }

        if (!response.ok) {
            let msg = data.message || 'Registration failed';
            if (data.validationErrors && typeof data.validationErrors === 'object') {
                const details = Object.values(data.validationErrors).join(', ');
                if (details) {
                    msg = `${msg}: ${details}`;
                }
            }
            throw new Error(msg);
        }
        return data;
    },

    async login(usernameOrEmail, password) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/auth/login`, {
                method: 'POST',
                headers: this.getHeaders(),
                body: JSON.stringify({ usernameOrEmail, password })
            });
        } catch (netErr) {
            throw this.formatNetworkError('/api/auth/login', netErr);
        }

        let data = {};
        const text = await response.text();
        try {
            data = text ? JSON.parse(text) : {};
        } catch (e) {
            data = { message: text || response.statusText };
        }

        if (!response.ok) {
            let msg = data.message || 'Invalid username or password';
            if (data.validationErrors && typeof data.validationErrors === 'object') {
                const details = Object.values(data.validationErrors).join(', ');
                if (details) {
                    msg = `${msg}: ${details}`;
                }
            }
            throw new Error(msg);
        }
        return data;
    },

    async logout() {
        try {
            await fetch(`${this.getBaseUrl()}/api/auth/logout`, {
                method: 'POST',
                headers: this.getHeaders()
            });
        } catch (e) {
            // Ignore network errors on logout
        }
    },

    async getMe(token) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/auth/me`, {
                method: 'GET',
                headers: this.getHeaders(token ? { 'Authorization': `Bearer ${token}` } : {})
            });
        } catch (netErr) {
            throw this.formatNetworkError('/api/auth/me', netErr);
        }

        if (!response.ok) {
            throw new Error('Session invalid or expired');
        }
        return await response.json();
    },

    // User Profile & Race History Endpoints
    async getUserProfile() {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/users/profile`, {
                headers: this.getHeaders()
            });
        } catch (netErr) {
            throw this.formatNetworkError('/api/users/profile', netErr);
        }
        if (!response.ok) {
            throw new Error('Failed to load user profile');
        }
        return await response.json();
    },

    async getUserHistory() {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/users/history`, {
                headers: this.getHeaders()
            });
        } catch (netErr) {
            throw this.formatNetworkError('/api/users/history', netErr);
        }
        if (!response.ok) {
            throw new Error('Failed to load race history');
        }
        return await response.json();
    },

    // Game Endpoints
    async createRoom(displayName, maxPlayers) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/rooms`, {
                method: 'POST',
                headers: this.getHeaders(),
                body: JSON.stringify({ displayName, maxPlayers: Number.parseInt(maxPlayers, 10) })
            });
        } catch (netErr) {
            throw this.formatNetworkError('/api/rooms', netErr);
        }

        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to create room');
        }
        return await response.json();
    },

    async joinRoom(roomCode, displayName) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/rooms/${encodeURIComponent(roomCode)}/join`, {
                method: 'POST',
                headers: this.getHeaders(),
                body: JSON.stringify({ displayName })
            });
        } catch (netErr) {
            throw this.formatNetworkError(`/api/rooms/${roomCode}/join`, netErr);
        }

        if (!response.ok) {
            let err = {};
            try {
                err = await response.json();
            } catch (e) {
                try {
                    const text = await response.text();
                    err = { message: text };
                } catch (e2) {}
            }
            if (response.status === 404) {
                throw new Error(err.message || 'Room not found. Please check the room code and try again.');
            }
            throw new Error(err.message || 'Failed to join room');
        }
        return await response.json();
    },

    async getRoomDetails(roomCode) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/rooms/${encodeURIComponent(roomCode)}`, {
                headers: this.getHeaders()
            });
        } catch (netErr) {
            throw this.formatNetworkError(`/api/rooms/${roomCode}`, netErr);
        }

        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to fetch room details');
        }
        return await response.json();
    },

    async leaveRoom(roomCode, token) {
        if (!roomCode) return;
        try {
            await fetch(`${this.getBaseUrl()}/api/rooms/${encodeURIComponent(roomCode)}/leave`, {
                method: 'POST',
                headers: this.getHeaders(token ? { 'X-Player-Token': token } : {})
            });
        } catch (netErr) {
            console.warn('[API] Leave room notice:', netErr);
        }
    },

    async startRace(roomCode, token) {
        let response;
        try {
            response = await fetch(`${this.getBaseUrl()}/api/rooms/${encodeURIComponent(roomCode)}/start`, {
                method: 'POST',
                headers: this.getHeaders({ 'X-Player-Token': token })
            });
        } catch (netErr) {
            throw this.formatNetworkError(`/api/rooms/${roomCode}/start`, netErr);
        }

        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to start race');
        }
        return await response.json();
    },

    async getResults(raceId, roomCode) {
        const url = `${this.getBaseUrl()}/api/races/${raceId}/results${roomCode ? `?roomCode=${encodeURIComponent(roomCode)}` : ''}`;
        let response;
        try {
            response = await fetch(url, { headers: this.getHeaders() });
        } catch (netErr) {
            throw this.formatNetworkError(`/api/races/${raceId}/results`, netErr);
        }

        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err.message || 'Failed to fetch race results');
        }
        return await response.json();
    }
};
