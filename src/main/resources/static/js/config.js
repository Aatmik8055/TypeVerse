/**
 * Global Configuration for TypeVerse Frontend
 * 
 * Production & Development Strategy:
 * Uses same-origin relative URLs by default.
 * Both Vite proxy and dev-server proxy on port 5173 forward /api/* and /ws/*
 * to Spring Boot on port 8085. This guarantees that whether accessed via
 * localhost:5173 or an HTTPS ngrok tunnel, requests remain same-origin,
 * eliminating mixed-content blocks and CORS issues.
 */
(function () {
    // 1. Check for manual URL override: ?backend=https://... or ?api=https://...
    try {
        const urlParams = new URLSearchParams(window.location.search);
        const queryBackend = urlParams.get('backend') || urlParams.get('api');
        if (queryBackend) {
            const cleanUrl = queryBackend.trim().replace(/\/+$/, '');
            localStorage.setItem('TYPEVERSE_BACKEND_URL', cleanUrl);
            localStorage.setItem('TYPINGRACE_BACKEND_URL', cleanUrl);
        }
    } catch (e) {}

    // 2. Check for saved override in localStorage
    let savedBackend = null;
    try {
        savedBackend = localStorage.getItem('TYPEVERSE_BACKEND_URL') || localStorage.getItem('TYPINGRACE_BACKEND_URL');
        if (savedBackend) {
            savedBackend = savedBackend.trim().replace(/\/+$/, '');
            // Safety guard: if stored URL points to localhost or 127.0.0.1 while accessed from an external host (e.g. ngrok),
            // it is an invalid local leftover that would brick external mobile clients. Purge it immediately.
            const locHost = window.location.hostname || '';
            const isExternalHost = locHost !== 'localhost' && locHost !== '127.0.0.1' && locHost !== '[::1]';
            if (isExternalHost && (savedBackend.includes('localhost') || savedBackend.includes('127.0.0.1'))) {
                console.warn('[CONFIG] Purging invalid localhost override on external host:', savedBackend);
                localStorage.removeItem('TYPEVERSE_BACKEND_URL');
                localStorage.removeItem('TYPINGRACE_BACKEND_URL');
                savedBackend = null;
            }
        }
    } catch (e) {}

    const loc = window.location;
    const isHttps = loc.protocol === 'https:';
    const wsProto = isHttps ? 'wss:' : 'ws:';

    let resolvedApiBase = '';
    let resolvedWsBase = '';

    if (savedBackend) {
        // Explicit user override
        resolvedApiBase = savedBackend;
        const targetIsHttps = resolvedApiBase.startsWith('https:');
        const targetWsProto = targetIsHttps ? 'wss:' : 'ws:';
        const hostPart = resolvedApiBase.replace(/^https?:\/\//i, '');
        resolvedWsBase = `${targetWsProto}//${hostPart}/ws/race`;
    } else {
        // Relative same-origin: all /api requests route through the port 5173 proxy
        // (or ngrok HTTPS tunnel) directly to Spring Boot on port 8085.
        resolvedApiBase = '';
        resolvedWsBase = `${wsProto}//${loc.host}/ws/race`;
    }

    window.CONFIG = {
        API_BASE_URL: resolvedApiBase,
        WS_BASE_URL: resolvedWsBase,

        setBackendUrl: function (url) {
            if (url && typeof url === 'string') {
                const clean = url.trim().replace(/\/+$/, '');
                localStorage.setItem('TYPEVERSE_BACKEND_URL', clean);
                localStorage.setItem('TYPINGRACE_BACKEND_URL', clean);
                console.log('[CONFIG] Backend URL set to:', clean);
            } else {
                localStorage.removeItem('TYPEVERSE_BACKEND_URL');
                localStorage.removeItem('TYPINGRACE_BACKEND_URL');
                console.log('[CONFIG] Reset to default relative proxy mode.');
            }
            window.location.reload();
        },

        getBackendUrl: function () {
            return this.API_BASE_URL || window.location.origin;
        }
    };

    console.log('[CONFIG] Config initialized:', {
        apiBase: window.CONFIG.API_BASE_URL || '(relative proxy)',
        wsBase: window.CONFIG.WS_BASE_URL,
        host: loc.host,
        protocol: loc.protocol
    });
})();
