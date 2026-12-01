const roomTabs = document.querySelectorAll('[data-room-tab]');
const roomPanels = document.querySelectorAll('.room-planning-panel');

function showRoomPanel() {
    const requestedPanel = window.location.hash.slice(1);
    const selectedPanel = Array.from(roomPanels).some(panel => panel.id === requestedPanel)
        ? requestedPanel
        : 'itinerary-panel';

    roomPanels.forEach(panel => {
        panel.hidden = panel.id !== selectedPanel;
    });

    roomTabs.forEach(tab => {
        const selected = tab.dataset.roomTab === selectedPanel;
        tab.classList.toggle('is-selected', selected);
        if (selected) {
            tab.setAttribute('aria-current', 'true');
        } else {
            tab.removeAttribute('aria-current');
        }
    });
}

showRoomPanel();
window.addEventListener('hashchange', showRoomPanel);

const expenseForm = document.querySelector('[data-expense-form]');
const expenseParticipants = expenseForm?.querySelector('input[name="participantIds"]');

if (expenseParticipants) {
    expenseForm.addEventListener('change', () => expenseParticipants.setCustomValidity(''));
    expenseForm.addEventListener('submit', event => {
        if (!expenseForm.querySelector('input[name="participantIds"]:checked')) {
            event.preventDefault();
            expenseParticipants.setCustomValidity('Select at least one person to split the expense with.');
            expenseParticipants.reportValidity();
        }
    });
}
