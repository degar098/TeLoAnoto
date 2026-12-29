# Glance uses WorkManager, which creates these by name.
-keep class * extends androidx.work.InputMerger { public <init>(); }
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# Same for the widget's tap actions.
-keep class * implements androidx.glance.appwidget.action.ActionCallback { public <init>(); }
