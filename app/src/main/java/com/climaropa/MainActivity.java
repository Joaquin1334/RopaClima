package com.climaropa;

import android.Manifest;
import android.app.Activity;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.webkit.JavascriptInterface;
import android.webkit.WebView;

public class MainActivity extends Activity {
    private WebView web;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private LocationListener listener;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        web = new WebView(this);
        web.getSettings().setJavaScriptEnabled(true);
        web.addJavascriptInterface(this, "Android");
        setContentView(web);
        web.loadUrl("file:///android_asset/index.html");
    }

    @JavascriptInterface
    public void pedirUbicacion() {
        runOnUiThread(() -> {
            if (checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) ubicar();
            else requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION}, 1);
        });
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permisos, int[] res) {
        if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) ubicar();
        else js("mensaje('Necesito el permiso de ubicación. Activalo en Ajustes y tocá Actualizar.')");
    }

    private void ubicar() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        detener();
        listener = new LocationListener() {
            @Override public void onLocationChanged(Location l) { detener(); enviar(l); }
            @Override public void onStatusChanged(String p, int s, Bundle b) {}
            @Override public void onProviderEnabled(String p) {}
            @Override public void onProviderDisabled(String p) {}
        };
        Location ultima = null;
        for (String p : lm.getProviders(true)) {
            try {
                Location l = lm.getLastKnownLocation(p);
                if (l != null && (ultima == null || l.getTime() > ultima.getTime())) ultima = l;
                lm.requestLocationUpdates(p, 0, 0, listener);
            } catch (SecurityException e) { /* proveedor no permitido */ }
        }
        final Location respaldo = ultima;
        handler.postDelayed(() -> {
            detener();
            if (respaldo != null) enviar(respaldo);
            else js("mensaje('No encontré tu ubicación. Encendé la ubicación y tocá Actualizar.')");
        }, 10000);
    }

    private void detener() {
        handler.removeCallbacksAndMessages(null);
        if (listener != null) ((LocationManager) getSystemService(LOCATION_SERVICE)).removeUpdates(listener);
    }

    private void enviar(Location l) {
        getSharedPreferences("ubicacion", MODE_PRIVATE).edit()
                .putString("lat", String.valueOf(l.getLatitude()))
                .putString("lon", String.valueOf(l.getLongitude())).apply();
        Widget.actualizar(this);
        js("cargar(" + l.getLatitude() + "," + l.getLongitude() + ")"); }

    private void js(String codigo) { web.evaluateJavascript(codigo, null); }

    @Override
    protected void onDestroy() { detener(); super.onDestroy(); }
}
