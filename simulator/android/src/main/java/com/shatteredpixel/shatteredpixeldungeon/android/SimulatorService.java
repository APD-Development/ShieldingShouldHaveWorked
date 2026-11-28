package com.shatteredpixel.shatteredpixeldungeon.android;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

//Keeps the Headless simulator alive while it is off the screen: a foreground service (with its notification) so Android
//does not stop the app, and a wake lock so the processor keeps working with the screen off. The game itself is run by
//SimulatorActivity's background loop; this class only holds the phone awake and shows what is going on.
public class SimulatorService extends Service {

	static final int NOTIFICATION = 7001;
	static final String ACTION_STOP = "com.charltonchris29.adhdpixeldungeon.simulator.STOP";
	private PowerManager.WakeLock wakeLock;

	static void start(Context c){
		wanted = true;
		Intent i = new Intent(c, SimulatorService.class);
		if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i);
		else c.startService(i);
	}

	//Android crashes the app if a service asked to start in the foreground is stopped before it got that far, so a
	//stop never reaches for the service directly: it is noted here, and the service ends itself (now if it is up,
	//or as soon as it has started).
	private static volatile boolean wanted;
	private static volatile SimulatorService running;

	static void stop(Context c){
		wanted = false;
		SimulatorService s = running;
		if (s != null) s.stopSelf();
	}

	//new text in the notification (called every few seconds by the background loop)
	static void show(Context c, String text){
		if (!wanted || running == null) return;
		try {
			c.getSystemService(NotificationManager.class).notify(NOTIFICATION, build(c, text));
		} catch (RuntimeException ignored){
			//notifications turned off: the simulator keeps running anyway
		}
	}

	private static Notification build(Context c, String text){
		Intent open = new Intent(c, SimulatorActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		PendingIntent pi = PendingIntent.getActivity(c, 1, open, PendingIntent.FLAG_IMMUTABLE);
		Notification.Builder b = Build.VERSION.SDK_INT >= 26
				? new Notification.Builder(c, SimulatorActivity.CHANNEL_RUNNING) : new Notification.Builder(c);
		String first = text == null || text.isEmpty() ? "Running" : text.split("\n")[0];
		b.setSmallIcon(android.R.drawable.stat_notify_sync).setContentTitle("APD Simulator is running")
				.setContentText(first).setStyle(new Notification.BigTextStyle().bigText(text == null ? "" : text))
				.setContentIntent(pi).setOngoing(true).setOnlyAlertOnce(true);
		//a Stop button on the notification: ends the runs without opening the app
		Intent stop = new Intent(c, SimulatorService.class).setAction(ACTION_STOP);
		b.addAction(new Notification.Action.Builder(null, "Stop", PendingIntent.getService(c, 2, stop, PendingIntent.FLAG_IMMUTABLE)).build());
		return b.build();
	}

	@Override
	public int onStartCommand(Intent intent, int flags, int startId){
		if (intent != null && ACTION_STOP.equals(intent.getAction())){
			//the game stops playing at its next frame; the background loop then sees nothing to play and ends this service
			com.shatteredpixel.shatteredpixeldungeon.apd.simulator.SimRuntime r = com.shatteredpixel.shatteredpixeldungeon.apd.simulator.SimRuntime.get();
			if (r != null) r.stopRequested = true;
			return START_NOT_STICKY;
		}
		Notification n = build(this, "Running with the screen away");
		//34 = Android 14, where the kind of foreground service must be named (1 << 30 is "special use")
		if (Build.VERSION.SDK_INT >= 34) startForeground(NOTIFICATION, n, 1 << 30);
		else startForeground(NOTIFICATION, n);
		running = this;
		if (!wanted){
			stopSelf();
			return START_NOT_STICKY;
		}
		if (wakeLock == null){
			PowerManager pm = getSystemService(PowerManager.class);
			wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "apdsim:running");
			wakeLock.setReferenceCounted(false);
		}
		wakeLock.acquire();
		return START_NOT_STICKY;
	}

	@Override
	public void onDestroy(){
		if (running == this) running = null;
		if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
		super.onDestroy();
	}

	//the app was swiped away: nothing is left to keep alive
	@Override
	public void onTaskRemoved(Intent rootIntent){
		stopSelf();
		super.onTaskRemoved(rootIntent);
	}

	@Override
	public IBinder onBind(Intent intent){
		return null;
	}
}
