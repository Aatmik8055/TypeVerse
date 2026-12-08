/**
 * Lobby & Room UI Controller
 */
const RoomUI = {
    renderLobby(roomDetails, isHost) {
        if (!roomDetails) return;

        const codeEl = document.getElementById('lobby-room-code');
        if (codeEl && roomDetails.roomCode) {
            codeEl.textContent = roomDetails.roomCode;
        }

        const participants = roomDetails.participants || [];
        const playerCount = (participants.length > 0)
            ? participants.length
            : (roomDetails.currentPlayers || 0);
        const maxCount = roomDetails.maxPlayers || 2;

        const occEl = document.getElementById('lobby-occupancy');
        if (occEl) {
            occEl.textContent = `${playerCount} / ${maxCount}`;
        }

        const rosterList = document.getElementById('roster-list');
        if (rosterList) {
            rosterList.innerHTML = '';

            participants.forEach((p, idx) => {
                const item = document.createElement('div');
                item.className = 'roster-item';
                
                const color = (typeof RaceUI !== 'undefined') ? RaceUI.getCarColor(idx) : '#ec4899';
                const carSvg = (typeof RaceUI !== 'undefined') 
                    ? RaceUI.createMuscleCarSvg(color, 54, 24) 
                    : `<span style="display:inline-block; width:12px; height:12px; border-radius:50%; background:${color};"></span>`;

                const isPlayerHost = !!(p.host !== undefined ? p.host : p.isHost);
                item.innerHTML = `
                    <span class="car-icon">${carSvg}</span>
                    <span class="racer-name">${escapeHtml(p.displayName || 'Racer')}</span>
                    ${isPlayerHost ? '<span class="host-badge">HOST</span>' : ''}
                `;
                rosterList.appendChild(item);
            });

            // Render dynamic Starting Grid in lobby
            if (typeof RaceUI !== 'undefined' && typeof RaceUI.renderLobbyTrack === 'function') {
                RaceUI.renderLobbyTrack(participants);
            }
        }

        // Host controls
        const hostControls = document.getElementById('host-controls');
        const waitingControls = document.getElementById('waiting-controls');
        const startBtn = document.getElementById('btn-start-race');

        const canStart = (roomDetails.canStart !== undefined)
            ? roomDetails.canStart
            : (playerCount >= 2);

        if (isHost) {
            if (hostControls) hostControls.classList.remove('hidden');
            if (waitingControls) waitingControls.classList.add('hidden');
            if (startBtn) {
                startBtn.disabled = !canStart;
                startBtn.title = canStart
                    ? "Start the race for all participants"
                    : `Waiting for at least 2 players (${playerCount} currently connected)`;
            }
        } else {
            if (hostControls) hostControls.classList.add('hidden');
            if (waitingControls) waitingControls.classList.remove('hidden');
        }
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
