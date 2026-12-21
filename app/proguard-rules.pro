# Keep Room database, generated implementations, and entities
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep @androidx.room.Entity class *
-keep class com.pop.notes.data.local.** { *; }
-keep class com.pop.notes.data.model.** { *; }

# Keep BroadcastReceivers and AppWidgetProvider declared in AndroidManifest.xml
-keep public class com.pop.notes.alarm.ReminderAlarmReceiver { public <init>(); }
-keep public class com.pop.notes.alarm.ReminderActionReceiver { public <init>(); }
-keep public class com.pop.notes.alarm.BootRescheduleReceiver { public <init>(); }
-keep public class com.pop.notes.widget.PopRemindersWidgetProvider { public <init>(); }

# Keep line numbers for crash diagnostics
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
