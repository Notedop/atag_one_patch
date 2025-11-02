package io.cordova.AtagUser;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.util.Log;

import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;

/* loaded from: classes.dex */
public class GetSSID extends CordovaPlugin {
    private static final String SSID = "ssid";
    private static final int REQUEST_CODE_LOCATION = 1001;
    private Context context;
    private CallbackContext callbackContext;

    @Override // org.apache.cordova.CordovaPlugin
    public boolean execute(String str, JSONArray jSONArray, CallbackContext callbackContext) {
        Log.d("AtagUser", "Get SSID execute: " + str);
        this.context = this.cordova.getActivity().getApplicationContext();
        this.callbackContext = callbackContext;

        if (SSID.equals(str)) {
            if (hasLocationPermission()) {
                getSSIDInfo();
            } else {
                requestLocationPermission();
            }
            return true;
        }
        Log.d("AtagUser", "Get SSID invalid action: " + str + " passed");
        return false;
    }

    private boolean hasLocationPermission() {
        return cordova.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private void requestLocationPermission() {
        Log.d("AtagUser", "Requesting ACCESS_FINE_LOCATION permission");
        cordova.requestPermission(this, REQUEST_CODE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION);
    }

    private void getSSIDInfo() {
        try {
            WifiManager wifiManager = (WifiManager) this.context.getSystemService(Context.WIFI_SERVICE);
            String ssid = wifiManager.getConnectionInfo().getSSID().replace("\"", "");
            Log.d("AtagUser", "Get SSID: " + ssid);
            callbackContext.success(ssid);
        } catch (Exception e) {
            Log.e("AtagUser", "Error getting SSID: " + e.getMessage());
            callbackContext.error("Failed to get SSID: " + e.getMessage());
        }
    }

    @Override
    public void onRequestPermissionResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQUEST_CODE_LOCATION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("AtagUser", "Location permission granted");
                getSSIDInfo();
            } else {
                Log.d("AtagUser", "Location permission denied");
                callbackContext.error("Location permission is required to get WiFi SSID");
            }
        }
    }
}
