package com.climaropa;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.widget.RemoteViews;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Scanner;
import org.json.JSONArray;
import org.json.JSONObject;

public class Widget extends AppWidgetProvider {
    static void actualizar(Context c) {
        int[] ids = AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, Widget.class));
        if (ids.length == 0) return;
        Intent i = new Intent(c, Widget.class).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE);
        c.sendBroadcast(i.putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids));
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        final PendingResult pendiente = goAsync();
        new Thread(() -> {
            RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
            v.setOnClickPendingIntent(R.id.raiz, PendingIntent.getActivity(c, 0,
                    new Intent(c, MainActivity.class), PendingIntent.FLAG_IMMUTABLE));
            try {
                SharedPreferences p = c.getSharedPreferences("ubicacion", Context.MODE_PRIVATE);
                if (p.contains("lat")) cargar(v, p.getString("lat", ""), p.getString("lon", ""));
                manager.updateAppWidget(ids, v);
            } catch (Exception e) {
                // Sin conexión: se mantiene el último dato mostrado
            } finally {
                pendiente.finish();
            }
        }).start();
    }

    private void cargar(RemoteViews v, String lat, String lon) throws Exception {
        URL url = new URL("https://api.open-meteo.com/v1/forecast?latitude=" + lat + "&longitude=" + lon
                + "&current=temperature_2m,apparent_temperature&hourly=precipitation_probability&forecast_hours=12&timezone=auto");
        HttpURLConnection con = (HttpURLConnection) url.openConnection();
        con.setConnectTimeout(4000);
        con.setReadTimeout(4000);
        JSONObject d;
        try (InputStream in = con.getInputStream(); Scanner s = new Scanner(in, "UTF-8")) {
            d = new JSONObject(s.useDelimiter("\\A").next());
        }
        JSONObject actual = d.getJSONObject("current");
        long t = Math.round(actual.getDouble("temperature_2m"));
        long st = Math.round(actual.getDouble("apparent_temperature"));
        JSONArray horas = d.getJSONObject("hourly").getJSONArray("precipitation_probability");
        int lluvia = 0;
        for (int i = 0; i < horas.length(); i++) lluvia = Math.max(lluvia, horas.optInt(i));
        // Mismos rangos que NIVELES en index.html
        int nivel = st >= 31 ? 1 : st >= 24 ? 2 : st >= 18 ? 3 : st >= 12 ? 4 : st >= 5 ? 5 : st >= -5 ? 6 : 7;
        v.setTextViewText(R.id.temp, t + "°C (ST " + st + "°)");
        v.setTextViewText(R.id.nivel, "Ropa nivel " + nivel);
        v.setTextViewText(R.id.lluvia, "Lluvia " + lluvia + "%" + (lluvia >= 30 ? " · paraguas ☂" : ""));
    }
}
