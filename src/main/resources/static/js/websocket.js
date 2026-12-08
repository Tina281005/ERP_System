let stompClient = null;

function connect() {
    const socket = new SockJS('/ws');
    stompClient = Stomp.over(socket);
    stompClient.connect({}, onConnected, onError);
}

function onConnected() {
    console.log('Connected to WebSocket');
    
    // Subscribe to various topics
    stompClient.subscribe('/topic/notifications', onNotificationReceived);
    stompClient.subscribe('/topic/dashboard', onDashboardUpdate);
    stompClient.subscribe('/topic/tasks', onTaskUpdate);
    stompClient.subscribe('/topic/payroll', onPayrollUpdate);
}

function onError(error) {
    console.error('Error connecting to WebSocket:', error);
    setTimeout(connect, 5000); // Try to reconnect after 5 seconds
}

function onNotificationReceived(payload) {
    const notification = JSON.parse(payload.body);
    showNotification(notification);
}

function onDashboardUpdate(payload) {
    const data = JSON.parse(payload.body);
    updateDashboard(data);
}

function onTaskUpdate(payload) {
    const task = JSON.parse(payload.body);
    updateTaskList(task);
}

function onPayrollUpdate(payload) {
    const payroll = JSON.parse(payload.body);
    updatePayrollData(payroll);
}

function showNotification(notification) {
    // Create notification element
    const notificationElement = document.createElement('div');
    notificationElement.className = 'notification';
    notificationElement.innerHTML = `
        <div class="notification-content">
            <div class="notification-message">${notification.message}</div>
            <div class="notification-time">${new Date(notification.timestamp).toLocaleTimeString()}</div>
        </div>
    `;
    
    // Add to notification container
    const container = document.getElementById('notification-container');
    if (container) {
        container.insertBefore(notificationElement, container.firstChild);
        
        // Auto-remove after 5 seconds
        setTimeout(() => {
            notificationElement.classList.add('fade-out');
            setTimeout(() => notificationElement.remove(), 500);
        }, 5000);
    }
}

// Initialize WebSocket connection when the page loads
document.addEventListener('DOMContentLoaded', function() {
    connect();
}); 