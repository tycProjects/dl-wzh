package com.materialisland
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
class IslandNotificationListener:NotificationListenerService(){
 override fun onNotificationPosted(sbn:StatusBarNotification?){val e=sbn?.notification?.extras?:return;val t=e.getCharSequence("android.title")?.toString().orEmpty();val b=e.getCharSequence("android.text")?.toString().orEmpty();if(t.isNotBlank()||b.isNotBlank())IslandService.updateNotification(if(b.isBlank())t else "$t · $b")}
}