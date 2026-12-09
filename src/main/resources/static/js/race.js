/**
 * Race Track & Live Typing Controller
 * Reference-matched dynamic asphalt racing track with muscle cars
 */
const RaceUI = {
    targetSentence: '',
    currentRaceId: null,
    sequenceCounter: 0,
    racerLanes: new Map(), // playerId -> { car, roadSurface, statsEl, carWidth }
    isRacing: false,
    lastBufferSendAt: 0,
    bufferSendTimer: null,
    pendingBufferValue: null,

    // Distinct color palette matching visual reference
    CAR_COLORS: [
        '#ec4899', // Hot Pink (Top car in reference image)
        '#f59e0b', // Amber / Golden Yellow (Bottom car in reference image)
        '#06b6d4', // Electric Cyan
        '#10b981', // Emerald Green
        '#a855f7', // Vibrant Purple
        '#f97316', // Flame Orange
        '#ef4444', // Racing Red
        '#3b82f6', // Cobalt Blue
        '#14b8a6', // Teal Green
        '#fb7185', // Coral Rose
        '#eab308', // Bright Yellow
        '#6366f1'  // Indigo
    ],

    getCarColor(index) {
        if (index < this.CAR_COLORS.length) {
            return this.CAR_COLORS[index];
        }
        // Golden angle distribution for infinite distinct vibrant colors
        const hue = Math.round((index * 137.508) % 360);
        return `hsl(${hue}, 85%, 55%)`;
    },

    /**
     * Vector muscle car SVG matching the reference image:
     * - Top-down American muscle car silhouette
     * - Dual bold white racing stripes clipped along hood, roof, and trunk
     * - Deep dark purple/violet tinted windshield and rear glass
     * - Framed side windows with chrome sill accents
     * - Aerodynamic side mirrors in body color
     * - Chrome front grille, headlights, chrome rear bumper, and taillights
     */
    createMuscleCarSvg(color, width = 100, height = 44) {
        const uid = 'c_' + Math.random().toString(36).substr(2, 9);
        return `
        <svg class="muscle-car-svg" width="${width}" height="${height}" viewBox="0 0 116 52" fill="none" xmlns="http://www.w3.org/2000/svg" style="filter: drop-shadow(0 4px 6px rgba(0,0,0,0.6));">
            <defs>
                <clipPath id="body_${uid}">
                    <path d="M 8,8 C 5,8 4,11 4,16 L 4,36 C 4,41 5,44 8,44 L 16,46 L 36,46 L 56,45 L 76,46 L 96,47 C 103,47 108,44 110,38 L 112,28 L 112,24 L 110,14 C 108,8 103,5 96,5 L 76,6 L 56,7 L 36,6 L 16,6 Z" />
                </clipPath>
            </defs>

            <!-- Base Chassis Underbody Shadow -->
            <path d="M 6,7 L 112,6 L 114,46 L 6,45 Z" fill="rgba(0,0,0,0.28)" />

            <!-- Main Car Body Outline -->
            <path d="M 8,8 C 5,8 4,11 4,16 L 4,36 C 4,41 5,44 8,44 L 16,46 L 36,46 L 56,45 L 76,46 L 96,47 C 103,47 108,44 110,38 L 112,28 L 112,24 L 110,14 C 108,8 103,5 96,5 L 76,6 L 56,7 L 36,6 L 16,6 Z" fill="${color}" stroke="#0f172a" stroke-width="1.2" />

            <!-- Dual White Racing Stripes (clipped precisely to car body contour) -->
            <g clip-path="url(#body_${uid})">
                <rect x="0" y="14" width="116" height="7.5" fill="#ffffff" />
                <rect x="0" y="30.5" width="116" height="7.5" fill="#ffffff" />
            </g>

            <!-- Front Windshield (Deep Purple Tinted Glass with Reflection Accent) -->
            <path d="M 66,11 C 72,10 77,9 79,8 L 79,44 C 77,43 72,42 66,41 Z" fill="#2d1945" stroke="#1d0f2e" stroke-width="1" />
            <path d="M 68,13 L 77,10" stroke="rgba(255,255,255,0.45)" stroke-width="1.2" stroke-linecap="round" />

            <!-- Rear Window (Deep Purple Tinted Glass with Reflection Accent) -->
            <path d="M 22,9 L 34,11 L 34,41 L 22,43 Z" fill="#2d1945" stroke="#1d0f2e" stroke-width="1" />
            <path d="M 24,11 L 32,13" stroke="rgba(255,255,255,0.35)" stroke-width="1.2" stroke-linecap="round" />

            <!-- Side Cabin Windows with Chrome Sills -->
            <rect x="34" y="7" width="32" height="4.5" rx="1.5" fill="#2d1945" stroke="#cbd5e1" stroke-width="0.8" />
            <rect x="34" y="40.5" width="32" height="4.5" rx="1.5" fill="#2d1945" stroke="#cbd5e1" stroke-width="0.8" />

            <!-- Aerodynamic Side Mirrors -->
            <path d="M 72,5 C 72,3 75,3 75,5 Z" fill="${color}" stroke="#0f172a" stroke-width="0.8" />
            <path d="M 72,47 C 72,49 75,49 75,47 Z" fill="${color}" stroke="#0f172a" stroke-width="0.8" />

            <!-- Front Grille & Chrome Bumper -->
            <path d="M 110,14 L 112,24 L 112,28 L 110,38" stroke="#e2e8f0" stroke-width="2" stroke-linecap="round" />
            <!-- Front Headlights (Warm Yellow Amber) -->
            <rect x="108.5" y="10" width="2" height="4" rx="1" fill="#fef08a" />
            <rect x="108.5" y="38" width="2" height="4" rx="1" fill="#fef08a" />

            <!-- Rear Chrome Bumper -->
            <line x1="4" y1="14" x2="4" y2="38" stroke="#cbd5e1" stroke-width="2" stroke-linecap="round" />
            <!-- Rear Taillights (Red) -->
            <line x1="4.5" y1="10" x2="4.5" y2="14" stroke="#ef4444" stroke-width="2.2" stroke-linecap="round" />
            <line x1="4.5" y1="38" x2="4.5" y2="42" stroke="#ef4444" stroke-width="2.2" stroke-linecap="round" />
        </svg>`;
    },

    /**
     * Calculates dynamic lane height and car sizing based on participating player count
     */
    calculateDimensions(playerCount) {
        const count = Math.max(1, playerCount);
        // Scale lane height dynamically: 88px for 2-3 players down to 54px for high player counts
        const laneHeight = Math.max(54, Math.min(88, Math.round(280 / Math.max(2, count))));
        const carWidth = Math.round(laneHeight * 1.25);
        const carHeight = Math.round(carWidth * 0.44);
        return { laneHeight, carWidth, carHeight };
    },

    /**
     * Renders the complete dynamic racetrack with:
     * - Top white line boundary
     * - Dynamic lanes according to player count (2 lanes for 2 players, 3 for 3, etc.)
     * - Fixed checkered finish line
     * - Dashed white lane dividers
     * - Bottom white line boundary
     * - Bottom alternating red/white kerb (rumble strip)
     * - Bottom green grass verge
     */
    renderTrackStructure(containerEl, participants, isLiveRace = true) {
        if (!containerEl) return;
        const count = Math.max(1, participants.length);
        const { laneHeight, carWidth, carHeight } = this.calculateDimensions(count);

        let lanesHtml = '';
        participants.forEach((p, idx) => {
            const color = this.getCarColor(idx);
            const isLast = (idx === count - 1);
            const isMe = (p.playerId === AppState.playerId);
            const isPlayerHost = !!(p.host !== undefined ? p.host : p.isHost);
            const hostBadge = isPlayerHost ? '<span class="host-badge" style="margin-left: 4px; font-size: 0.65rem; padding: 1px 5px; font-weight: var(--font-weight-bold);">HOST</span>' : '';
            const youBadge = isMe ? '<span class="you-tag">(You)</span>' : '';
            const statsText = isLiveRace ? '0 WPM • 0%' : 'Ready';

            lanesHtml += `
            <div class="race-lane" id="lane-${containerEl.id}-${p.playerId}" style="height: ${laneHeight}px;">
                <div class="lane-racer-info">
                    <span class="racer-dot" style="background: ${color}; color: ${color};"></span>
                    <div class="racer-meta">
                        <span class="racer-name" title="${escapeHtml(p.displayName)}">${escapeHtml(p.displayName)}${youBadge}${hostBadge}</span>
                        <span class="racer-stats" id="lane-stats-${containerEl.id}-${p.playerId}">${statsText}</span>
                    </div>
                </div>
                <div class="lane-road-surface" id="road-${containerEl.id}-${p.playerId}">
                    <div class="car-sprite" id="car-${containerEl.id}-${p.playerId}" style="left: 4px;">
                        ${this.createMuscleCarSvg(color, carWidth, carHeight)}
                    </div>
                </div>
            </div>
            ${!isLast ? '<div class="track-lane-divider"></div>' : ''}
            `;
        });

        containerEl.innerHTML = `
            <!-- Top Solid White Line -->
            <div class="track-top-white-line"></div>

            <!-- Fixed Checkered Finish Line -->
            <div class="finish-line-marker">
                <div class="finish-label">FINISH</div>
            </div>

            <!-- Dynamic Lanes Container -->
            <div class="track-lanes-container">
                ${lanesHtml}
            </div>

            <!-- Bottom Solid White Line -->
            <div class="track-bottom-white-line"></div>

            <!-- Bottom Red & White Rumble Strip (Kerb) -->
            <div class="track-rumble-strip"></div>

            <!-- Bottom Green Grass Verge -->
            <div class="track-grass-strip"></div>
        `;
    },

    /**
     * Initializes the live race screen track, sentence, and countdown
     */
    setupRace(raceStartData, participants) {
        this.targetSentence = raceStartData.sentence;
        this.currentRaceId = raceStartData.raceId;
        this.sequenceCounter = 0;
        this.isRacing = false;
        this.lastBufferSendAt = 0;
        this.localCorrectChars = 0;
        this.localErrorChars = 0;
        this.pendingBufferValue = null;
        if (this.bufferSendTimer) {
            clearTimeout(this.bufferSendTimer);
            this.bufferSendTimer = null;
        }

        // Render Sentence
        this.updateSentenceDisplay(0);

        // Reset Header Stats
        document.getElementById('stat-wpm').textContent = '0';
        document.getElementById('stat-acc').textContent = '100';
        document.getElementById('stat-prog').textContent = '0';

        const inputEl = document.getElementById('typing-input');
        inputEl.value = '';
        inputEl.disabled = true;
        inputEl.classList.remove('paste-blocked', 'input-error');
        const pasteWarn = document.getElementById('paste-warning');
        if (pasteWarn) pasteWarn.classList.add('hidden');

        // Render live race track
        const trackContainer = document.getElementById('track-container');
        this.renderTrackStructure(trackContainer, participants, true);

        // Store references for live progress movement
        this.racerLanes.clear();
        const { carWidth } = this.calculateDimensions(participants.length);

        participants.forEach(p => {
            const carEl = document.getElementById(`car-track-container-${p.playerId}`);
            const roadEl = document.getElementById(`road-track-container-${p.playerId}`);
            const statsEl = document.getElementById(`lane-stats-track-container-${p.playerId}`);
            if (carEl && roadEl) {
                this.racerLanes.set(p.playerId, {
                    car: carEl,
                    roadSurface: roadEl,
                    statsEl: statsEl,
                    carWidth: carWidth
                });
            }
        });

        // Start Countdown
        this.startCountdown(raceStartData.countdownSeconds || 3);
    },

    /**
     * Dynamically updates the lobby Starting Grid preview whenever players join or leave
     */
    renderLobbyTrack(participants) {
        const lobbyLaneCount = document.getElementById('lobby-lane-count');
        if (lobbyLaneCount) {
            lobbyLaneCount.textContent = participants.length;
        }
        const lobbyTrack = document.getElementById('lobby-track-container');
        if (lobbyTrack) {
            this.renderTrackStructure(lobbyTrack, participants, false);
        }
    },

    startCountdown(seconds) {
        const overlay = document.getElementById('countdown-overlay');
        const numberEl = document.getElementById('countdown-number');
        overlay.classList.remove('hidden');

        let remaining = seconds;
        numberEl.textContent = remaining;

        const interval = setInterval(() => {
            remaining--;
            if (remaining > 0) {
                numberEl.textContent = remaining;
            } else if (remaining === 0) {
                numberEl.textContent = 'GO!';
                setTimeout(() => {
                    clearInterval(interval);
                    overlay.classList.add('hidden');
                    this.unlockTyping();
                }, 700);
            }
        }, 1000);
    },

    unlockTyping() {
        this.isRacing = true;
        const inputEl = document.getElementById('typing-input');
        inputEl.disabled = false;
        inputEl.focus();
    },

    updateSentenceDisplay(correctIndex, errorLength = 0) {
        const typedSpan = document.getElementById('text-typed');
        const wrongSpan = document.getElementById('text-wrong');
        const currentSpan = document.getElementById('text-current');
        const remainingSpan = document.getElementById('text-remaining');

        const typed = this.targetSentence.substring(0, correctIndex);
        const wrongEnd = Math.min(this.targetSentence.length, correctIndex + Math.max(0, errorLength));
        const wrong = this.targetSentence.substring(correctIndex, wrongEnd);
        const current = (wrongEnd < this.targetSentence.length)
            ? this.targetSentence.charAt(wrongEnd) : '';
        const remaining = (wrongEnd + 1 < this.targetSentence.length)
            ? this.targetSentence.substring(wrongEnd + 1) : '';

        typedSpan.textContent = typed;
        if (wrongSpan) wrongSpan.textContent = wrong;
        currentSpan.textContent = current;
        remainingSpan.textContent = remaining;

        const inputEl = document.getElementById('typing-input');
        if (inputEl) {
            inputEl.classList.toggle('input-error', this.isRacing && errorLength > 0);
        }
    },

    /**
     * Updates car position and lane stats based on WebSocket progress event
     */
    updatePlayerProgress(data) {
        const laneInfo = this.racerLanes.get(data.playerId);
        if (laneInfo && laneInfo.roadSurface) {
            const roadWidth = laneInfo.roadSurface.clientWidth;
            const finishLineOffset = 50; // Finish line marker width + margin from right
            const maxTravel = Math.max(20, roadWidth - laneInfo.carWidth - finishLineOffset);
            const targetLeft = Math.round(data.progress * maxTravel);

            laneInfo.car.style.left = `${targetLeft}px`;

            if (laneInfo.statsEl) {
                laneInfo.statsEl.textContent = `${Math.round(data.wpm)} WPM • ${Math.round(data.progress * 100)}%`;
            }
        }

        // If progress is for the current local player
        if (data.playerId === AppState.playerId) {
            document.getElementById('stat-wpm').textContent = Math.round(data.wpm);
            document.getElementById('stat-acc').textContent = Math.round(data.accuracy);
            document.getElementById('stat-prog').textContent = Math.round(data.progress * 100);
            if (!this.isRacing || ((this.localErrorChars || 0) === 0 && data.correctCharacters >= (this.localCorrectChars || 0))) {
                this.updateSentenceDisplay(data.correctCharacters, 0);
            }
        }
    },

    handleKeyInput(e) {
        if (!this.isRacing) return;

        // Skip non-character keys (e.g. Shift, Control, Alt)
        if (e.key.length === 1) {
            this.sequenceCounter++;
            raceWs.sendTypingInput(this.currentRaceId, this.sequenceCounter, e.key, 'CHARACTER');
        }
    },

    handleBufferInput(value) {
        if (!this.isRacing) return;

        // Instant local character highlight so fast typists see zero visual lag
        let localMatch = 0;
        const limit = Math.min(this.targetSentence.length, value.length);
        while (localMatch < limit && this.targetSentence.charAt(localMatch) === value.charAt(localMatch)) {
            localMatch++;
        }
        const errorLength = Math.max(0, value.length - localMatch);
        this.localCorrectChars = localMatch;
        this.localErrorChars = errorLength;
        this.updateSentenceDisplay(localMatch, errorLength);

        const now = Date.now();
        const isCompletion = value.length >= this.targetSentence.length && localMatch >= this.targetSentence.length;
        const flushSend = (buf) => {
            this.lastBufferSendAt = Date.now();
            this.sequenceCounter++;
            raceWs.sendTypingInput(this.currentRaceId, this.sequenceCounter, buf, 'BUFFER');
        };

        if (isCompletion || (now - this.lastBufferSendAt) >= 45) {
            if (this.bufferSendTimer) {
                clearTimeout(this.bufferSendTimer);
                this.bufferSendTimer = null;
            }
            this.pendingBufferValue = null;
            flushSend(value);
            return;
        }

        this.pendingBufferValue = value;
        if (!this.bufferSendTimer) {
            const delay = Math.max(10, 45 - (now - this.lastBufferSendAt));
            this.bufferSendTimer = setTimeout(() => {
                this.bufferSendTimer = null;
                if (this.isRacing && this.pendingBufferValue !== null) {
                    const latest = this.pendingBufferValue;
                    this.pendingBufferValue = null;
                    flushSend(latest);
                }
            }, delay);
        }
    },

    renderResults(finishedData) {
        this.isRacing = false;
        if (this.bufferSendTimer) {
            clearTimeout(this.bufferSendTimer);
            this.bufferSendTimer = null;
        }
        this.pendingBufferValue = null;
        const inputEl = document.getElementById('typing-input');
        inputEl.disabled = true;
        inputEl.classList.remove('input-error');

        const winnerName = finishedData.winnerDisplayName || 'Winner';
        document.getElementById('winner-announcement').textContent = `🎉 ${winnerName} Wins!`;

        const tbody = document.getElementById('standings-tbody');
        tbody.innerHTML = '';

        finishedData.results.forEach((r, idx) => {
            const tr = document.createElement('tr');
            if (r.winner) {
                tr.className = 'winner-row';
            }
            const color = this.getCarColor(idx);
            tr.innerHTML = `
                <td>#${idx + 1} ${r.winner ? '🏆' : ''}</td>
                <td>
                    <span style="display: inline-block; width: 10px; height: 10px; border-radius: 50%; background: ${color}; margin-right: 8px;"></span>
                    ${escapeHtml(r.displayName)}
                </td>
                <td>${Math.round(r.progress * 100)}%</td>
                <td>${Math.round(r.wpm)} WPM</td>
                <td>${Math.round(r.accuracy)}%</td>
            `;
            tbody.appendChild(tr);
        });
    }
};

function escapeHtml(text) {
    if (!text) return '';
    return text.replace(/[&<>"']/g, function(m) {
        return {
            '&': '&amp;',
            '<': '&lt;',
            '>': '&gt;',
            '"': '&quot;',
            "'": '&#039;'
        }[m];
    });
}
