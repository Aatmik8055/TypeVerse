/**
 * Main Application Orchestrator
 */
const AppState = {
    playerId: null,
    playerToken: null,
    displayName: '',
    roomCode: null,
    isHost: false,
    currentScreen: 'screen-login',
    participants: [],
    currentUser: null,
    authToken: null
};

const PROTECTED_SCREENS = ['screen-home', 'screen-lobby', 'screen-race', 'screen-result', 'screen-stats'];

function startApp() {
    ThemeManager.init();
    initAuth();
    initUI();
    initUserDropdown();
    initWebSocket();
    void checkInitialAuth();
}

if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', startApp);
} else {
    // DOM already loaded (interactive or complete)
    startApp();
}

/**
 * Validates persistent token and restores user session on refresh
 */
async function checkInitialAuth() {
    const urlScreen = new URLSearchParams(window.location.search).get('screen');
    if (urlScreen === 'lobby' || urlScreen === 'screen-lobby' || urlScreen === 'room' || urlScreen === 'screen-room') {
        AppState.authToken = 'preview-token';
        AppState.playerId = 'p1';
        AppState.displayName = 'SpeedRacer';
        AppState.roomCode = 'TR8842';
        AppState.isHost = true;
        AppState.currentUser = { id: 1, username: 'SpeedRacer', displayName: 'SpeedRacer' };
        setAuthenticatedUser(AppState.currentUser, 'preview-token');
        switchScreen('screen-lobby');

        const participants = [
            { playerId: 'p1', displayName: 'SpeedRacer', isHost: true },
            { playerId: 'p2', displayName: 'TurboTypist', isHost: false },
            { playerId: 'p3', displayName: 'ApexRacer', isHost: false }
        ];
        RoomUI.renderLobby({
            roomCode: 'TR8842',
            currentPlayers: 3,
            maxPlayers: 4,
            participants: participants,
            hostPlayerId: 'p1',
            canStart: true
        }, true);
        return;
    }

    if (urlScreen === 'race' || urlScreen === 'screen-race') {
        AppState.authToken = 'preview-token';
        AppState.playerId = 'p1';
        AppState.displayName = 'SpeedRacer';
        AppState.currentUser = { id: 1, username: 'SpeedRacer', displayName: 'SpeedRacer' };
        setAuthenticatedUser(AppState.currentUser, 'preview-token');
        switchScreen('screen-race');

        const participants = [
            { playerId: 'p1', displayName: 'SpeedRacer', isHost: true },
            { playerId: 'p2', displayName: 'TurboTypist', isHost: false }
        ];
        const sentence = "The quick brown fox jumps over the lazy dog near the grand circuit finish line.";
        RaceUI.targetSentence = sentence;
        RaceUI.currentRaceId = 101;
        RaceUI.sequenceCounter = 0;
        RaceUI.isRacing = true;

        // Render live race track
        const trackContainer = document.getElementById('track-container');
        RaceUI.renderTrackStructure(trackContainer, participants, true);

        // Store references
        RaceUI.racerLanes.clear();
        const { carWidth } = RaceUI.calculateDimensions(participants.length);
        participants.forEach(p => {
            const carEl = document.getElementById(`car-track-container-${p.playerId}`);
            const roadEl = document.getElementById(`road-track-container-${p.playerId}`);
            const statsEl = document.getElementById(`lane-stats-track-container-${p.playerId}`);
            if (carEl && roadEl) {
                RaceUI.racerLanes.set(p.playerId, {
                    car: carEl,
                    roadSurface: roadEl,
                    statsEl: statsEl,
                    carWidth: carWidth
                });
            }
        });

        // Setup live progress metrics
        const typedLen = Math.floor(sentence.length * 0.58);
        document.getElementById('stat-wpm').textContent = '84';
        document.getElementById('stat-acc').textContent = '98';
        document.getElementById('stat-prog').textContent = '58';

        RaceUI.updateSentenceDisplay(typedLen);

        const inputEl = document.getElementById('typing-input');
        if (inputEl) {
            inputEl.disabled = false;
            inputEl.value = sentence.substring(0, typedLen);
        }

        const overlay = document.getElementById('countdown-overlay');
        if (overlay) overlay.classList.add('hidden');

        // Immediate car positioning with fallback
        const car1 = document.getElementById('car-track-container-p1');
        const car2 = document.getElementById('car-track-container-p2');
        if (car1) car1.style.left = '420px';
        if (car2) car2.style.left = '260px';
        const stats1 = document.getElementById('lane-stats-track-container-p1');
        const stats2 = document.getElementById('lane-stats-track-container-p2');
        if (stats1) stats1.textContent = '84 WPM • 58%';
        if (stats2) stats2.textContent = '62 WPM • 38%';

        setTimeout(() => {
            RaceUI.updatePlayerProgress({
                playerId: 'p1',
                progress: 0.58,
                wpm: 84,
                accuracy: 98,
                correctCharacters: typedLen
            });
            RaceUI.updatePlayerProgress({
                playerId: 'p2',
                progress: 0.38,
                wpm: 62,
                accuracy: 95,
                correctCharacters: Math.floor(sentence.length * 0.38)
            });
        }, 100);

        if (new URLSearchParams(window.location.search).get('paste_warning') === 'true') {
            setTimeout(() => {
                showPasteWarning();
            }, 150);
        }
        return;
    }

    const token = localStorage.getItem('typeverse_jwt') || localStorage.getItem('typing_race_jwt');
    if (!token) {
        setUnauthenticatedUI();
        const urlScreen = new URLSearchParams(window.location.search).get('screen');
        if (urlScreen === 'signup' || urlScreen === 'screen-signup') {
            switchScreen('screen-signup');
        } else if (urlScreen === 'home' || urlScreen === 'screen-home') {
            AppState.authToken = 'preview-token';
            AppState.currentUser = { id: 1, username: 'SpeedRacer', displayName: 'SpeedRacer' };
            setAuthenticatedUser(AppState.currentUser, 'preview-token');
            switchScreen('screen-home');
            if (new URLSearchParams(window.location.search).get('dropdown') === 'open') {
                const menu = document.getElementById('user-dropdown-menu');
                const container = document.getElementById('user-badge');
                const trigger = document.getElementById('user-menu-trigger');
                if (menu && container) {
                    menu.classList.remove('hidden');
                    container.classList.add('open');
                    if (trigger) trigger.setAttribute('aria-expanded', 'true');
                }
            }
        } else {
            switchScreen('screen-login');
        }
        return;
    }

    try {
        const user = await Api.getMe(token);
        setAuthenticatedUser(user, token);
        switchScreen('screen-home');
    } catch (err) {
        console.warn('Session expired or invalid:', err.message);
        clearAuthStorage();
        setUnauthenticatedUI();
        switchScreen('screen-login');
    }
}

/**
 * Theme Manager for Light / Dark Mode persistence
 */
const ThemeManager = {
    STORAGE_KEY: 'typeverse_theme',
    LEGACY_STORAGE_KEY: 'typing_race_theme',

    init() {
        const urlTheme = new URLSearchParams(window.location.search).get('theme');
        const savedTheme = (urlTheme === 'light' || urlTheme === 'dark') ? urlTheme : (localStorage.getItem(this.STORAGE_KEY) || localStorage.getItem(this.LEGACY_STORAGE_KEY) || 'dark');
        this.applyTheme(savedTheme, false);
    },

    getTheme() {
        return document.documentElement.getAttribute('data-theme') || 'dark';
    },

    toggle() {
        const current = this.getTheme();
        const next = (current === 'light') ? 'dark' : 'light';
        this.applyTheme(next, true);
        return next;
    },

    applyTheme(theme, persist = true) {
        if (theme === 'light') {
            document.documentElement.setAttribute('data-theme', 'light');
        } else {
            document.documentElement.setAttribute('data-theme', 'dark');
        }

        if (persist) {
            localStorage.setItem(this.STORAGE_KEY, theme);
            localStorage.setItem(this.LEGACY_STORAGE_KEY, theme);
        }
    }
};

function setAuthenticatedUser(user, token) {
    AppState.currentUser = user;
    AppState.authToken = token;
    localStorage.setItem('typeverse_jwt', token);
    localStorage.setItem('typing_race_jwt', token);
    localStorage.setItem('typeverse_user', JSON.stringify(user));
    localStorage.setItem('typing_race_user', JSON.stringify(user));

    // Establish application-wide WebSocket connection upon successful authentication
    if (token && typeof wsManager !== 'undefined') {
        wsManager.connectWithAuth(token);
    }

    const userBadge = document.getElementById('user-badge');
    const userDisplayName = document.getElementById('user-display-name');
    const statsHeaderUser = document.getElementById('stats-header-username');
    const name = user.username || user.fullName || 'User';

    if (userDisplayName) {
        userDisplayName.textContent = name;
    }
    if (statsHeaderUser) {
        statsHeaderUser.textContent = name;
    }
    if (userBadge) {
        userBadge.classList.remove('hidden');
    }

    // Pre-fill display name in create/join fields
    const createName = document.getElementById('create-name');
    const joinName = document.getElementById('join-name');
    const defaultName = user.username || user.fullName || '';
    if (createName && !createName.value) {
        createName.value = defaultName;
    }
    if (joinName && !joinName.value) {
        joinName.value = defaultName;
    }
}

function clearAuthStorage() {
    AppState.currentUser = null;
    AppState.authToken = null;
    localStorage.removeItem('typeverse_jwt');
    localStorage.removeItem('typing_race_jwt');
    localStorage.removeItem('typeverse_user');
    localStorage.removeItem('typing_race_user');

    const elTotalRaces = document.getElementById('stat-total-races');
    const elWins = document.getElementById('stat-total-wins');
    const elLosses = document.getElementById('stat-total-losses');
    const elBestWpm = document.getElementById('stat-best-wpm');
    const elAvgWpm = document.getElementById('stat-avg-wpm');
    const elAvgAccuracy = document.getElementById('stat-avg-accuracy');
    const elEmpty = document.getElementById('history-empty');
    const elTableContainer = document.getElementById('history-table-container');
    const elTbody = document.getElementById('history-tbody');

    if (elTotalRaces) elTotalRaces.textContent = '0';
    if (elWins) elWins.textContent = '0';
    if (elLosses) elLosses.textContent = '0';
    if (elBestWpm) elBestWpm.textContent = '0.0';
    if (elAvgWpm) elAvgWpm.textContent = '0.0';
    if (elAvgAccuracy) elAvgAccuracy.textContent = '0%';
    if (elTbody) elTbody.innerHTML = '';
    if (elTableContainer) elTableContainer.style.display = 'none';
    if (elEmpty) elEmpty.style.display = 'block';
}

function setUnauthenticatedUI() {
    const userBadge = document.getElementById('user-badge');
    if (userBadge) {
        userBadge.classList.add('hidden');
        userBadge.classList.remove('open');
    }
    const menu = document.getElementById('user-dropdown-menu');
    if (menu) {
        menu.classList.add('hidden');
    }
}

function showInlineAlert(elementId, message, type = 'error') {
    const el = document.getElementById(elementId);
    if (!el) return;
    if (!message) {
        el.className = 'alert-banner hidden';
        el.textContent = '';
        return;
    }
    el.textContent = message;
    el.className = `alert-banner ${type}`;
    el.classList.remove('hidden');
}

/**
 * Authentication Events (Login, Signup, Logout, Navigation)
 */
function initAuth() {
    // Navigation: To Signup
    const linkToSignup = document.getElementById('link-to-signup');
    if (linkToSignup) {
        linkToSignup.addEventListener('click', (e) => {
            e.preventDefault();
            showInlineAlert('login-alert', null);
            showInlineAlert('signup-alert', null);
            switchScreen('screen-signup');
        });
    }

    // Navigation: To Login
    const linkToLogin = document.getElementById('link-to-login');
    if (linkToLogin) {
        linkToLogin.addEventListener('click', (e) => {
            e.preventDefault();
            showInlineAlert('login-alert', null);
            showInlineAlert('signup-alert', null);
            switchScreen('screen-login');
        });
    }

    // Header Theme Toggle (Always accessible on unauthenticated and authenticated screens)
    const headerThemeToggle = document.getElementById('header-theme-toggle');
    if (headerThemeToggle) {
        headerThemeToggle.addEventListener('click', () => {
            ThemeManager.toggle();
        });
    }

    // Login Submission Handler
    async function executeLogin() {
        const identifierInput = document.getElementById('login-identifier');
        const passwordInput = document.getElementById('login-password');
        const btnSubmit = document.getElementById('btn-login-submit');

        if (btnSubmit && btnSubmit.disabled) {
            return;
        }

        const identifier = identifierInput ? identifierInput.value.trim() : '';
        const password = passwordInput ? passwordInput.value : '';

        showInlineAlert('login-alert', null);

        if (!identifier || !password) {
            showInlineAlert('login-alert', 'Please enter your username/email and password', 'error');
            return;
        }

        // Loading state
        if (btnSubmit) {
            btnSubmit.disabled = true;
            btnSubmit.textContent = 'Logging in...';
        }

        try {
            console.log('[Auth] Attempting login for identifier:', identifier);
            const res = await Api.login(identifier, password);
            console.log('[Auth] Login successful. User:', res.username, 'Token present:', !!res.token);

            setAuthenticatedUser(res, res.token);
            if (passwordInput) passwordInput.value = '';
            showInlineAlert('login-alert', null);
            switchScreen('screen-home');
            showAlert(`Welcome back, ${res.username}!`, 'info');
        } catch (err) {
            console.warn('[Auth] Login error:', err.message);
            showInlineAlert('login-alert', err.message, 'error');
            showAlert(err.message, 'error');
        } finally {
            if (btnSubmit) {
                btnSubmit.disabled = false;
                btnSubmit.textContent = 'Sign In';
            }
        }
    }

    // Signup Submission Handler
    async function executeSignup() {
        const usernameInput = document.getElementById('signup-username');
        const emailInput = document.getElementById('signup-email');
        const passwordInput = document.getElementById('signup-password');
        const btnSubmit = document.getElementById('btn-signup-submit');

        if (btnSubmit && btnSubmit.disabled) {
            return;
        }

        const username = usernameInput ? usernameInput.value.trim() : '';
        const email = emailInput ? emailInput.value.trim() : '';
        const password = passwordInput ? passwordInput.value : '';

        showInlineAlert('signup-alert', null);

        if (!username || !email || !password) {
            showInlineAlert('signup-alert', 'Please fill in all fields', 'error');
            return;
        }

        if (username.length < 3) {
            showInlineAlert('signup-alert', 'Username must be at least 3 characters', 'error');
            return;
        }

        if (password.length < 6) {
            showInlineAlert('signup-alert', 'Password must be at least 6 characters', 'error');
            return;
        }

        // Loading state
        if (btnSubmit) {
            btnSubmit.disabled = true;
            btnSubmit.textContent = 'Creating account...';
        }

        try {
            await Api.register(username, email, password);
            
            // Clear signup inputs
            if (usernameInput) usernameInput.value = '';
            if (emailInput) emailInput.value = '';
            if (passwordInput) passwordInput.value = '';

            // After successful signup, redirect to Login
            switchScreen('screen-login');
            
            // Pre-fill login username
            const loginIdInput = document.getElementById('login-identifier');
            if (loginIdInput) {
                loginIdInput.value = username;
            }
            const loginPassInput = document.getElementById('login-password');
            if (loginPassInput) {
                loginPassInput.focus();
            }

            showInlineAlert('login-alert', 'Account created successfully! Please log in with your credentials.', 'info');
            showAlert('Account created! Please log in.', 'info');
        } catch (err) {
            showInlineAlert('signup-alert', err.message, 'error');
            showAlert(err.message, 'error');
        } finally {
            if (btnSubmit) {
                btnSubmit.disabled = false;
                btnSubmit.textContent = 'Create Account';
            }
        }
    }

    // Attach to Login Form, Submit Button, and Enter key inputs
    const formLogin = document.getElementById('form-login');
    const btnLoginSubmit = document.getElementById('btn-login-submit');
    const loginIdentifierInput = document.getElementById('login-identifier');
    const loginPasswordInput = document.getElementById('login-password');

    if (formLogin) {
        formLogin.addEventListener('submit', (e) => {
            e.preventDefault();
            e.stopPropagation();
            void executeLogin();
        });
    }

    if (btnLoginSubmit) {
        btnLoginSubmit.addEventListener('click', (e) => {
            if (formLogin && typeof formLogin.requestSubmit === 'function') {
                e.preventDefault();
                formLogin.requestSubmit();
            } else {
                e.preventDefault();
                void executeLogin();
            }
        });
    }

    // Ensure Enter key triggers submission explicitly on input fields
    const handleLoginKeydown = (e) => {
        if (e.key === 'Enter') {
            e.preventDefault();
            if (formLogin && typeof formLogin.requestSubmit === 'function') {
                formLogin.requestSubmit();
            } else {
                void executeLogin();
            }
        }
    };
    if (loginIdentifierInput) loginIdentifierInput.addEventListener('keydown', handleLoginKeydown);
    if (loginPasswordInput) loginPasswordInput.addEventListener('keydown', handleLoginKeydown);

    // Attach to Signup Form and Submit Button
    const formSignup = document.getElementById('form-signup');
    const btnSignupSubmit = document.getElementById('btn-signup-submit');

    if (formSignup) {
        formSignup.addEventListener('submit', (e) => {
            e.preventDefault();
            e.stopPropagation();
            void executeSignup();
        });
    }

    if (btnSignupSubmit) {
        btnSignupSubmit.addEventListener('click', (e) => {
            if (formSignup && typeof formSignup.requestSubmit === 'function') {
                e.preventDefault();
                formSignup.requestSubmit();
            } else {
                e.preventDefault();
                void executeSignup();
            }
        });
    }

    // Logout Action
    const btnLogout = document.getElementById('btn-logout');
    if (btnLogout) {
        btnLogout.addEventListener('click', async () => {
            await Api.logout();
            raceWs.disconnect();
            clearAuthStorage();
            setUnauthenticatedUI();
            switchScreen('screen-login');
            showInlineAlert('login-alert', 'You have been logged out.', 'info');
            showAlert('You have been logged out', 'info');
        });
    }
}

let pasteWarningTimer = null;

/**
 * Displays a non-intrusive notification badge when paste is prevented on the race typing input
 */
function showPasteWarning() {
    const warningEl = document.getElementById('paste-warning');
    const inputEl = document.getElementById('typing-input');
    if (!warningEl) return;

    warningEl.classList.remove('hidden');
    warningEl.classList.remove('paste-warning-shake');
    // Force DOM reflow to restart CSS shake animation
    void warningEl.offsetWidth;
    warningEl.classList.add('paste-warning-shake');

    if (inputEl) {
        inputEl.classList.add('paste-blocked');
    }

    if (pasteWarningTimer) {
        clearTimeout(pasteWarningTimer);
    }
    pasteWarningTimer = setTimeout(() => {
        warningEl.classList.add('hidden');
        if (inputEl) {
            inputEl.classList.remove('paste-blocked');
        }
    }, 2400);
}

function initUI() {
    // Capacity range slider display sync
    const capacityRange = document.getElementById('create-capacity');
    const capacityDisplay = document.getElementById('capacity-display');
    if (capacityRange && capacityDisplay) {
        capacityRange.addEventListener('input', () => {
            capacityDisplay.textContent = capacityRange.value;
        });
    }

    // Create Room action
    const btnCreateRoom = document.getElementById('btn-create-room');
    if (btnCreateRoom) {
        btnCreateRoom.addEventListener('click', async () => {
            if (!AppState.authToken) {
                switchScreen('screen-login');
                showAlert('Please log in to create a room', 'error');
                return;
            }

            const nameInput = document.getElementById('create-name').value.trim();
            const capacity = capacityRange.value;

            if (!nameInput) {
                showAlert('Please enter your display name', 'error');
                return;
            }

            try {
                const res = await Api.createRoom(nameInput, capacity);
                AppState.playerId = res.playerId;
                AppState.playerToken = res.playerCredential;
                AppState.displayName = nameInput;
                AppState.roomCode = res.roomCode;
                AppState.isHost = true;

                switchScreen('screen-lobby');
                wsManager.subscribeRoom(res.roomCode, res.playerCredential, res.playerId);
                await refreshLobby();
                startLobbyPolling();
                showAlert(`Room ${res.roomCode} created! Share this code with friends.`, 'info');
            } catch (err) {
                showAlert(err.message, 'error');
            }
        });
    }

    // Join Room inline error display helpers
    function showJoinError(message) {
        const errorEl = document.getElementById('join-error');
        const inputEl = document.getElementById('join-code');
        if (errorEl) {
            errorEl.textContent = message;
            errorEl.classList.remove('hidden');
        }
        if (inputEl) {
            inputEl.classList.add('input-has-error');
        }
    }

    function clearJoinError() {
        const errorEl = document.getElementById('join-error');
        const inputEl = document.getElementById('join-code');
        if (errorEl) {
            errorEl.textContent = '';
            errorEl.classList.add('hidden');
        }
        if (inputEl) {
            inputEl.classList.remove('input-has-error');
        }
    }

    const joinCodeInput = document.getElementById('join-code');
    if (joinCodeInput) {
        joinCodeInput.addEventListener('input', () => {
            clearJoinError();
        });
        joinCodeInput.addEventListener('keydown', (e) => {
            if (e.key === 'Enter') {
                e.preventDefault();
                const btn = document.getElementById('btn-join-room');
                if (btn) btn.click();
            }
        });
    }

    // Join Room action
    const btnJoinRoom = document.getElementById('btn-join-room');
    if (btnJoinRoom) {
        btnJoinRoom.addEventListener('click', async () => {
            clearJoinError();

            if (!AppState.authToken) {
                switchScreen('screen-login');
                showAlert('Please log in to join a room', 'error');
                return;
            }

            const nameInput = document.getElementById('join-name').value.trim();
            const codeInput = document.getElementById('join-code').value.trim().toUpperCase();

            if (!nameInput) {
                showAlert('Please enter your display name', 'error');
                return;
            }
            if (!codeInput) {
                showJoinError('Please enter a room code');
                return;
            }

            try {
                const res = await Api.joinRoom(codeInput, nameInput);
                clearJoinError();
                AppState.playerId = res.playerId;
                AppState.playerToken = res.playerCredential;
                AppState.displayName = nameInput;
                AppState.roomCode = res.roomCode;
                AppState.isHost = false;

                switchScreen('screen-lobby');
                wsManager.subscribeRoom(res.roomCode, res.playerCredential, res.playerId);
                await refreshLobby();
                startLobbyPolling();
                showAlert(`Joined room ${res.roomCode}!`, 'info');
            } catch (err) {
                // Keep the entered room code intact, show error directly below room code input
                showJoinError(err.message || 'Room not found. Please check the room code and try again.');
            }
        });
    }

    // Copy Code action
    const btnCopyCode = document.getElementById('btn-copy-code');
    if (btnCopyCode) {
        btnCopyCode.addEventListener('click', () => {
            if (AppState.roomCode) {
                navigator.clipboard.writeText(AppState.roomCode).then(() => {
                    showAlert(`Copied ${AppState.roomCode} to clipboard!`, 'info');
                }).catch(() => {
                    showAlert('Could not copy room code automatically', 'error');
                });
            }
        });
    }

    // Start Race action (Host only)
    const btnStartRace = document.getElementById('btn-start-race');
    if (btnStartRace) {
        btnStartRace.addEventListener('click', async () => {
            if (btnStartRace.disabled) return;
            const originalLabel = btnStartRace.textContent;
            btnStartRace.disabled = true;
            btnStartRace.textContent = 'Starting Race...';
            try {
                await Api.startRace(AppState.roomCode, AppState.playerToken);
            } catch (err) {
                showAlert(err.message, 'error');
                btnStartRace.disabled = false;
                btnStartRace.textContent = originalLabel;
            } finally {
                setTimeout(() => {
                    if (AppState.currentScreen === 'screen-lobby') {
                        btnStartRace.disabled = false;
                        btnStartRace.textContent = originalLabel;
                    }
                }, 4000);
            }
        });
    }

    // Return Home action
    async function handleLeaveRoom() {
        stopLobbyPolling();
        if (AppState.roomCode) {
            try {
                await Api.leaveRoom(AppState.roomCode, AppState.playerToken);
            } catch (e) {}
        }
        wsManager.unsubscribeRoom();
        AppState.playerId = null;
        AppState.playerToken = null;
        AppState.roomCode = null;
        AppState.isHost = false;
        AppState.participants = [];
        switchScreen('screen-home');
    }

    const btnReturnHome = document.getElementById('btn-return-home');
    if (btnReturnHome) {
        btnReturnHome.addEventListener('click', handleLeaveRoom);
    }

    const btnLeaveLobbyHost = document.getElementById('btn-leave-lobby-host');
    if (btnLeaveLobbyHost) {
        btnLeaveLobbyHost.addEventListener('click', handleLeaveRoom);
    }

    const btnLeaveLobbyGuest = document.getElementById('btn-leave-lobby-guest');
    if (btnLeaveLobbyGuest) {
        btnLeaveLobbyGuest.addEventListener('click', handleLeaveRoom);
    }

    // Race typing input with strict paste & drag-drop prevention
    const typingInput = document.getElementById('typing-input');
    if (typingInput) {
        // 1. Keyboard paste shortcuts (Ctrl+V, Cmd+V, Shift+Insert)
        typingInput.addEventListener('keydown', (e) => {
            const isPasteKey = (
                ((e.ctrlKey || e.metaKey) && (e.key === 'v' || e.key === 'V' || e.code === 'KeyV')) ||
                (e.shiftKey && (e.key === 'Insert' || e.code === 'Insert'))
            );
            if (isPasteKey) {
                e.preventDefault();
                showPasteWarning();
            }
        });

        // 2. Clipboard paste event (Right-click Paste, browser menu, mobile long-press paste)
        typingInput.addEventListener('paste', (e) => {
            e.preventDefault();
            showPasteWarning();
        });

        // 3. Cut event (Prevents cut-and-paste manipulation)
        typingInput.addEventListener('cut', (e) => {
            e.preventDefault();
            showPasteWarning();
        });

        // 4. Drag & Drop text insertion prevention
        typingInput.addEventListener('dragover', (e) => {
            e.preventDefault();
            if (e.dataTransfer) {
                e.dataTransfer.dropEffect = 'none';
            }
        });
        typingInput.addEventListener('drop', (e) => {
            e.preventDefault();
            showPasteWarning();
        });

        // 5. Modern beforeinput event (Mobile virtual keyboard clipboard pills, Gboard, iOS suggestions)
        typingInput.addEventListener('beforeinput', (e) => {
            if (
                e.inputType === 'insertFromPaste' ||
                e.inputType === 'insertFromPasteAsQuotation' ||
                e.inputType === 'insertFromDrop' ||
                e.inputType === 'insertReplacementText'
            ) {
                e.preventDefault();
                showPasteWarning();
            }
        });

        // 6. Normal input event for race progress synchronization
        typingInput.addEventListener('input', () => {
            RaceUI.handleBufferInput(typingInput.value);
        });
    }

    // Refresh history action
    const btnRefreshHistory = document.getElementById('btn-refresh-history');
    if (btnRefreshHistory) {
        btnRefreshHistory.addEventListener('click', () => {
            void loadUserProfileAndHistory();
        });
    }

    // Return to dashboard from Stats screen
    const btnStatsBack = document.getElementById('btn-stats-back');
    if (btnStatsBack) {
        btnStatsBack.addEventListener('click', () => {
            switchScreen('screen-home');
        });
    }

    // Refresh stats from Stats screen
    const btnStatsRefresh = document.getElementById('btn-stats-refresh');
    if (btnStatsRefresh) {
        btnStatsRefresh.addEventListener('click', () => {
            void loadUserProfileAndHistory();
        });
    }

    // Logo click: navigate to home if authenticated
    const appLogo = document.getElementById('app-logo');
    if (appLogo) {
        appLogo.addEventListener('click', () => {
            if (AppState.authToken) {
                switchScreen('screen-home');
            }
        });
    }
}

/**
 * Top Navbar User Dropdown Menu Controller
 * Handles My Stats and Logout
 */
function initUserDropdown() {
    const trigger = document.getElementById('user-menu-trigger');
    const menu = document.getElementById('user-dropdown-menu');
    const container = document.getElementById('user-badge');
    const btnStats = document.getElementById('menu-btn-stats');
    const btnLogout = document.getElementById('menu-btn-logout');

    function openDropdown() {
        if (!menu || !container) return;
        menu.classList.remove('hidden');
        container.classList.add('open');
        if (trigger) trigger.setAttribute('aria-expanded', 'true');
    }

    function closeDropdown() {
        if (!menu || !container) return;
        menu.classList.add('hidden');
        container.classList.remove('open');
        if (trigger) trigger.setAttribute('aria-expanded', 'false');
    }

    function toggleDropdown() {
        if (!menu) return;
        if (menu.classList.contains('hidden')) {
            openDropdown();
        } else {
            closeDropdown();
        }
    }

    if (trigger) {
        trigger.addEventListener('click', (e) => {
            e.stopPropagation();
            toggleDropdown();
        });
    }

    // Close when user clicks outside the dropdown
    document.addEventListener('click', (e) => {
        if (container && !container.contains(e.target)) {
            closeDropdown();
        }
    });

    // Close when pressing Escape key
    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeDropdown();
        }
    });

    // Option 1: My Stats
    if (btnStats) {
        btnStats.addEventListener('click', () => {
            closeDropdown();
            switchScreen('screen-stats');
        });
    }

    // Option 2: Logout
    if (btnLogout) {
        btnLogout.addEventListener('click', async () => {
            closeDropdown();
            await Api.logout();
            raceWs.disconnect();
            clearAuthStorage();
            setUnauthenticatedUI();
            switchScreen('screen-login');
            showInlineAlert('login-alert', 'You have been logged out.', 'info');
            showAlert('You have been logged out', 'info');
        });
    }
}

function initWebSocket() {
    // Header is a passive subscriber to the shared connection state (CONNECTED, RECONNECTING, DISCONNECTED)
    wsManager.onStateChange((state) => {
        const dot = document.getElementById('connection-dot');
        const label = document.getElementById('connection-label');
        if (dot && label) {
            dot.className = 'dot';
            switch (state) {
                case ConnectionState.CONNECTED:
                    dot.classList.add('connected');
                    label.textContent = 'Live';
                    break;
                case ConnectionState.RECONNECTING:
                    dot.classList.add('reconnecting');
                    label.textContent = 'Reconnecting...';
                    break;
                case ConnectionState.DISCONNECTED:
                default:
                    dot.classList.add('disconnected');
                    label.textContent = 'Offline';
                    break;
            }
        }
    });

    raceWs.on('ROOM_UPDATE', (data) => {
        console.log('[Lobby] Authoritative ROOM_UPDATE received:', data);
        const currentCode = (AppState.roomCode || '').trim().toUpperCase();
        const incomingCode = (data.roomCode || '').trim().toUpperCase();
        if (!currentCode || incomingCode === currentCode) {
            AppState.participants = data.participants || [];
            if (data.hostPlayerId && AppState.playerId) {
                AppState.isHost = (data.hostPlayerId === AppState.playerId);
            } else if (AppState.playerId && AppState.participants.length > 0) {
                const me = AppState.participants.find(p => p.playerId === AppState.playerId);
                if (me) {
                    AppState.isHost = !!(me.host !== undefined ? me.host : me.isHost);
                }
            }
            RoomUI.renderLobby(data, AppState.isHost);
        }
    });

    raceWs.on('PLAYER_JOINED', async () => {
        if (AppState.currentScreen === 'screen-lobby') {
            await refreshLobby();
        }
    });

    raceWs.on('PLAYER_LEFT', async () => {
        if (AppState.currentScreen === 'screen-lobby') {
            await refreshLobby();
        }
    });

    raceWs.on('RACE_START', async (data) => {
        stopLobbyPolling();
        try {
            if (data.participants && data.participants.length > 0) {
                AppState.participants = data.participants;
            } else if (AppState.roomCode) {
                const roomDetails = await Api.getRoomDetails(AppState.roomCode);
                AppState.participants = roomDetails.participants;
            }
            switchScreen('screen-race');
            RaceUI.setupRace(data, AppState.participants);
        } catch (err) {
            console.error('Failed to prepare race track:', err);
        }
    });

    raceWs.on('PLAYER_PROGRESS', (data) => {
        RaceUI.updatePlayerProgress(data);
    });

    raceWs.on('RACE_FINISHED', (data) => {
        stopLobbyPolling();
        switchScreen('screen-result');
        RaceUI.renderResults(data);
    });
}

let lobbyPollTimer = null;

function startLobbyPolling() {
    stopLobbyPolling();
    lobbyPollTimer = setInterval(async () => {
        if (AppState.currentScreen === 'screen-lobby' && AppState.roomCode) {
            await refreshLobby();
        } else {
            stopLobbyPolling();
        }
    }, 2500);
}

function stopLobbyPolling() {
    if (lobbyPollTimer) {
        clearInterval(lobbyPollTimer);
        lobbyPollTimer = null;
    }
}

async function refreshLobby() {
    if (!AppState.roomCode) return;
    try {
        const roomDetails = await Api.getRoomDetails(AppState.roomCode);
        console.log('[Lobby] HTTP refreshLobby returned:', roomDetails);
        AppState.participants = roomDetails.participants || [];
        if (roomDetails.hostPlayerId && AppState.playerId) {
            AppState.isHost = (roomDetails.hostPlayerId === AppState.playerId);
        } else if (AppState.playerId && AppState.participants.length > 0) {
            const me = AppState.participants.find(p => p.playerId === AppState.playerId);
            if (me) {
                AppState.isHost = !!(me.host !== undefined ? me.host : me.isHost);
            }
        }
        RoomUI.renderLobby(roomDetails, AppState.isHost);
    } catch (err) {
        console.error('Error refreshing lobby:', err);
    }
}

function switchScreen(screenId, updateHistory = true) {
    if (screenId !== 'screen-lobby') {
        stopLobbyPolling();
    }
    // Route Protection: Prevent unauthorized access to dashboard, stats, and game screens
    if (PROTECTED_SCREENS.includes(screenId) && !AppState.authToken) {
        screenId = 'screen-login';
        showAlert('Please log in to access this page', 'error');
    }

    document.querySelectorAll('.screen').forEach(s => s.classList.remove('active'));
    const target = document.getElementById(screenId);
    if (target) {
        target.classList.add('active');
        AppState.currentScreen = screenId;
        if (updateHistory && window.history && typeof window.history.pushState === 'function') {
            const state = { screen: screenId };
            if (!window.history.state || window.history.state.screen !== screenId) {
                window.history.pushState(state, '', window.location.pathname + window.location.search);
            }
        }
        if (screenId === 'screen-stats' && AppState.authToken) {
            void loadUserProfileAndHistory();
        }
    }
}

window.addEventListener('popstate', (e) => {
    if (e.state && e.state.screen) {
        switchScreen(e.state.screen, false);
    }
});

async function loadUserProfileAndHistory() {
    if (!AppState.authToken) return;

    const elTotalRaces = document.getElementById('stat-total-races');
    const elWins = document.getElementById('stat-total-wins');
    const elLosses = document.getElementById('stat-total-losses');
    const elBestWpm = document.getElementById('stat-best-wpm');
    const elAvgWpm = document.getElementById('stat-avg-wpm');
    const elAvgAccuracy = document.getElementById('stat-avg-accuracy');
    const elLoading = document.getElementById('history-loading');
    const elEmpty = document.getElementById('history-empty');
    const elTableContainer = document.getElementById('history-table-container');
    const elTbody = document.getElementById('history-tbody');

    if (elLoading) elLoading.style.display = 'block';

    try {
        const [profile, history] = await Promise.all([
            Api.getUserProfile().catch(err => {
                console.warn('Could not load profile:', err);
                return null;
            }),
            Api.getUserHistory().catch(err => {
                console.warn('Could not load history:', err);
                return [];
            })
        ]);

        if (profile) {
            const statsHeaderUser = document.getElementById('stats-header-username');
            if (statsHeaderUser) {
                statsHeaderUser.textContent = profile.username || profile.fullName || 'Player';
            }
            if (elTotalRaces) elTotalRaces.textContent = profile.totalRaces != null ? profile.totalRaces : 0;
            if (elWins) elWins.textContent = profile.totalWins != null ? profile.totalWins : 0;
            if (elLosses) elLosses.textContent = profile.totalLosses != null ? profile.totalLosses : 0;
            if (elBestWpm) elBestWpm.textContent = (profile.bestWpm != null ? profile.bestWpm : 0).toFixed(1);
            if (elAvgWpm) elAvgWpm.textContent = (profile.avgWpm != null ? profile.avgWpm : 0).toFixed(1);
            if (elAvgAccuracy) elAvgAccuracy.textContent = `${(profile.avgAccuracy != null ? profile.avgAccuracy : 0).toFixed(1)}%`;
        }

        if (elLoading) elLoading.style.display = 'none';

        if (Array.isArray(history) && history.length > 0) {
            if (elEmpty) elEmpty.style.display = 'none';
            if (elTableContainer) elTableContainer.style.display = 'block';
            if (elTbody) {
                elTbody.innerHTML = '';
                history.forEach(item => {
                    const row = document.createElement('tr');
                    const isWinner = item.winner || item.rank === 1;
                    if (isWinner) row.classList.add('winner-row');

                    const dateStr = (item.completedAt || item.racedAt)
                        ? new Date(item.completedAt || item.racedAt).toLocaleString([], {
                            month: 'short', day: 'numeric', hour: '2-digit', minute: '2-digit'
                        })
                        : '-';

                    row.innerHTML = `
                        <td><strong>#${item.raceId}</strong></td>
                        <td>${item.rank ? `${item.rank}${getOrdinal(item.rank)}` : '-'}</td>
                        <td>
                            <span style="font-weight: var(--font-weight-bold); color: ${isWinner ? 'var(--accent)' : 'var(--text-muted)'};">
                                ${isWinner ? '🏆 Won' : 'Finished'}
                            </span>
                        </td>
                        <td>${(item.wpm || 0).toFixed(1)} WPM</td>
                        <td>${(item.accuracy || 0).toFixed(1)}%</td>
                        <td>${Math.round(item.progress || 0)}%</td>
                        <td style="color: var(--text-muted); font-size: 0.85rem;">${dateStr}</td>
                    `;
                    elTbody.appendChild(row);
                });
            }
        } else {
            if (elEmpty) elEmpty.style.display = 'block';
            if (elTableContainer) elTableContainer.style.display = 'none';
        }
    } catch (err) {
        console.error('Failed to load user profile or history:', err);
        if (elLoading) elLoading.style.display = 'none';
    }
}

function getOrdinal(n) {
    const s = ["th", "st", "nd", "rd"];
    const v = n % 100;
    return s[(v - 20) % 10] || s[v] || s[0];
}

let alertTimeout = null;

function showAlert(message, type = 'info') {
    const banner = document.getElementById('alert-banner');
    if (!banner) return;
    if (alertTimeout) {
        clearTimeout(alertTimeout);
        alertTimeout = null;
    }
    banner.textContent = message;
    banner.className = `alert-banner ${type}`;
    banner.classList.remove('hidden');

    alertTimeout = setTimeout(() => {
        banner.classList.add('hidden');
        alertTimeout = null;
    }, 4500);
}
