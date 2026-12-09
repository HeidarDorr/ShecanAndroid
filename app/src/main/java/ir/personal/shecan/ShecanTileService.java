package ir.personal.shecan;

import android.app.PendingIntent;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;

public final class ShecanTileService extends TileService {
    private StateHub hub;
    private final StateHub.Listener listener=this::render;
    private boolean listening;
    @Override public void onStartListening() {
        super.onStartListening(); listening=true;
        hub=StateHub.get(this); hub.refresh(); hub.add(listener); render();
    }
    @Override public void onStopListening() {
        listening=false; if(hub!=null) hub.remove(listener);
        super.onStopListening();
    }
    @Override public void onDestroy() {
        if(hub!=null) hub.remove(listener);
        super.onDestroy();
    }
    private void render() {
        if(!listening) return;
        Tile tile=getQsTile(); if(tile==null) return;
        boolean enabled=hub.toggleOn();
        String subtitle=enabled?Messages.title(hub.phase):
            (Store.enabled(this)?"متوقف؛ ضربه برای ادامه":"خاموش");
        tile.setLabel(getString(R.string.tile_label));
        tile.setSubtitle(subtitle);
        tile.setIcon(Icon.createWithResource(this,R.drawable.ic_tile));
        // ACTIVE means the user requested automatic updates, NOT DNS/VPN success.
        // A persisted desired flag alone never lights up a stopped process.
        tile.setState(enabled?Tile.STATE_ACTIVE:Tile.STATE_INACTIVE);
        tile.setContentDescription("آپدیت شکن؛ "+(enabled?"فعال؛ ":"غیرفعال؛ ")+subtitle);
        tile.updateTile();
    }
    @Override public void onClick() {
        super.onClick();
        if(isLocked()) unlockAndRun(this::toggle); else toggle();
    }
    private void toggle() {
        if(StateHub.get(this).toggleOn()) {
            if(!Commands.disable(this)) openApp();
        } else if(!Store.configured(this) || !Commands.enable(this)) openApp();
        render();
    }
    private void openApp() {
        PendingIntent p=PendingIntent.getActivity(this,13,new Intent(this,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        startActivityAndCollapse(p);
    }
}
