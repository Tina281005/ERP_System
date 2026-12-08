package com.example.demo.service;

import com.example.demo.model.Notification;
import org.springframework.stereotype.Service;
import java.util.List;

@Service
public interface NotificationService {
    Notification saveNotification(Notification notification);
    List<Notification> getUnreadNotifications();
    void markAsRead(Long notificationId);
    void markAllAsRead();
} 