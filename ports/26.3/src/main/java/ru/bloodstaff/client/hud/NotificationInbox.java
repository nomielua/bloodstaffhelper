package ru.bloodstaff.client.hud;

public final class NotificationInbox {
    public static void record(String owner,String title,String body){FeatureAlerts.push(owner,"notice",title,body,"shield");}
}
