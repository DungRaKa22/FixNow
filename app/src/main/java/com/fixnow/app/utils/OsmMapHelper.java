package com.fixnow.app.utils;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.fixnow.app.R;

import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.Polygon;

import java.util.List;

public class OsmMapHelper {

    public static final double DEFAULT_ZOOM = 15.0;

    public static void setupMapView(MapView mapView, double centerLat, double centerLng, double zoomLevel) {
        if (mapView == null) return;

        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(zoomLevel > 0 ? zoomLevel : DEFAULT_ZOOM);

        GeoPoint center = new GeoPoint(centerLat, centerLng);
        mapView.getController().setCenter(center);
    }

    public static Marker addMarker(MapView mapView, double lat, double lng, String title, String snippet) {
        if (mapView == null) return null;

        Marker marker = new Marker(mapView);
        marker.setPosition(new GeoPoint(lat, lng));
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        if (title != null) marker.setTitle(title);
        if (snippet != null) marker.setSnippet(snippet);

        mapView.getOverlays().add(marker);
        mapView.invalidate();
        return marker;
    }

    public static Marker addTechnicianMarker(MapView mapView, double lat, double lng, String title, String snippet) {
        if (mapView == null) return null;

        Marker marker = new Marker(mapView);
        marker.setPosition(new GeoPoint(lat, lng));
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
        if (title != null) marker.setTitle(title);
        if (snippet != null) marker.setSnippet(snippet);

        Context context = mapView.getContext();
        if (context != null) {
            Drawable icon = ContextCompat.getDrawable(context, R.drawable.ic_marker_tech);
            if (icon != null) {
                Drawable wrapped = DrawableCompat.wrap(icon.mutate());
                DrawableCompat.setTint(wrapped, ContextCompat.getColor(context, R.color.tertiary_container));
                marker.setIcon(wrapped);
            }
        }

        mapView.getOverlays().add(marker);
        mapView.invalidate();
        return marker;
    }

    public static Polygon addRadiusCircle(MapView mapView, double centerLat, double centerLng, double radiusMeters) {
        if (mapView == null) return null;

        Polygon circle = new Polygon(mapView);
        List<GeoPoint> points = Polygon.pointsAsCircle(new GeoPoint(centerLat, centerLng), radiusMeters);
        circle.setPoints(points);
        circle.setFillColor(Color.argb(35, 0, 55, 141)); // Xanh nhạt bán trong suốt
        circle.setStrokeColor(Color.argb(120, 0, 55, 141));
        circle.setStrokeWidth(2.0f);

        mapView.getOverlays().add(0, circle); // Đặt dưới các marker
        mapView.invalidate();
        return circle;
    }

    public static void clearOverlays(MapView mapView) {
        if (mapView == null) return;
        mapView.getOverlays().clear();
        mapView.invalidate();
    }
}
