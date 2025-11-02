package io.cordova.AtagUser;

import static android.content.Context.WIFI_SERVICE;

import android.Manifest;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.wifi.WifiManager;
import android.util.Log;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.SocketException;
import java.net.SocketTimeoutException;
import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.apache.cordova.PluginResult;
import org.json.JSONArray;

/* loaded from: classes.dex */
public class UdpSwitcher extends CordovaPlugin {
    private static final int PORT = 11000;
    private static final String PROPERTY_SES_LISTEN = "busyListening";
    private static final String PROPERTY_SES_STOP = "stopListening";
    private static final int TIMEOUT_MS = 25000;
    private static final int REQUEST_CODE_LOCATION = 1003;
    private static boolean closing = false;
    private static boolean listen = false;
    private Context context;
    DatagramSocket socket;
    private String LISTEN = "listen";
    private String CLOSE = "close";
    private int counter = 0;
    private CallbackContext pendingCallbackContext;

    @Override // org.apache.cordova.CordovaPlugin
    public boolean execute(String str, JSONArray jSONArray, final CallbackContext callbackContext) {
        Log.d("AtagUser", "UDP Switch execute: " + str);
        this.context = this.cordova.getActivity().getApplicationContext();
        if (this.LISTEN.equals(str)) {
            // Check for location permission (required for WiFi multicast on Android 10+)
            if (!cordova.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
                Log.d("AtagUser", "UDP Switcher requesting ACCESS_FINE_LOCATION permission");
                this.pendingCallbackContext = callbackContext;
                cordova.requestPermission(this, REQUEST_CODE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION);
                return true;
            }

            new Thread(new Runnable() { // from class: io.cordova.AtagUser.UdpSwitcher.1
                @Override // java.lang.Runnable
                public void run() {
                    if (UdpSwitcher.closing) {
                        UdpSwitcher.listen = false;
                    }
                    while (UdpSwitcher.closing) {
                    }
                    UdpSwitcher.listen = true;
                    SharedPreferences.Editor editorEdit = UdpSwitcher.this.context.getSharedPreferences("UdpSwitcher", 0).edit();
                    editorEdit.putBoolean(UdpSwitcher.PROPERTY_SES_LISTEN, UdpSwitcher.listen);
                    editorEdit.commit();
                    UdpSwitcher.this.startListening(callbackContext);
                }
            }).start();
            return true;
        }
        if (this.CLOSE.equals(str)) {
            if (!listen) {
                return true;
            }
            closing = true;
            Log.d("AtagUser", "UDP Switcher closing");
            listen = false;
            this.counter = 0;
            return true;
        }
        Log.d("AtagUser", "UDP Switcher invalid action : " + str + " passed");
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startListening(CallbackContext callbackContext){
        Log.d("AtagUser", "UDP Switcher listening");
        WifiManager wifi =(WifiManager) context.getSystemService(WIFI_SERVICE);
        WifiManager.MulticastLock lock = wifi.createMulticastLock("atag");
        lock.acquire();
        try {
            DatagramSocket datagramSocket = new DatagramSocket(PORT);
            this.socket = datagramSocket;
            datagramSocket.setBroadcast(true);
            this.socket.setSoTimeout(TIMEOUT_MS);
            int i = 1024;
            byte[] bArr = new byte[1024];
            SharedPreferences sharedPreferences = this.context.getSharedPreferences("UdpSwitcher", 0);
            while (listen) {
                while (listen) {
                    try {
                        DatagramPacket datagramPacket = new DatagramPacket(bArr, i);
                        this.socket.receive(datagramPacket);
                        if (closing) {
                            listen = false;
                        } else {
                            String str = new String(datagramPacket.getData(), 0, datagramPacket.getLength());
                            Log.d("AtagUser", "UDP Switcher received response " + str);
                            String[] strArrSplit = str.split("\\s+");
                            PluginResult pluginResult = new PluginResult(PluginResult.Status.OK, strArrSplit[1] + " " + datagramPacket.getAddress().getHostAddress() + " " + strArrSplit[2].replaceAll("[\\(\\)]", ""));
                            pluginResult.setKeepCallback(true);
                            callbackContext.sendPluginResult(pluginResult);
                            this.counter = 0;
                            if (Boolean.valueOf(sharedPreferences.getBoolean(PROPERTY_SES_STOP, false)).booleanValue()) {
                                listen = false;
                            }
                        }
                        i = 1024;
                    } catch (SocketTimeoutException unused) {
                        Log.d("AtagUser", "UDP Switcher timed out");
                        int i2 = this.counter + 1;
                        this.counter = i2;
                        if (i2 == 2) {
                            PluginResult pluginResult2 = new PluginResult(PluginResult.Status.ERROR, "Timeout!");
                            pluginResult2.setKeepCallback(true);
                            callbackContext.sendPluginResult(pluginResult2);
                        }
                        if (Boolean.valueOf(sharedPreferences.getBoolean(PROPERTY_SES_STOP, false)).booleanValue()) {
                            listen = false;
                        }
                        i = 1024;
                    }
                }
            }
            this.socket.close();
            closing = false;
            SharedPreferences.Editor editorEdit = sharedPreferences.edit();
            editorEdit.putBoolean(PROPERTY_SES_LISTEN, listen);
            editorEdit.commit();
            this.counter = 0;
            Log.d("AtagUser", "UDP Switcher finished listening");
        } catch (SocketException e) {
            e.printStackTrace();
        } catch (IOException e2) {
            e2.printStackTrace();
        }
        finally {
            Log.d("AtagUser", "UDP Switcher releasing lock");
            lock.release();
        }
    }

    public static Boolean getListen() {
        return Boolean.valueOf(listen);
    }

    @Override
    public void onRequestPermissionResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQUEST_CODE_LOCATION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("AtagUser", "UDP Switcher: Location permission granted, starting listener");
                // Permission granted, now start the listening process
                final CallbackContext callbackContext = this.pendingCallbackContext;

                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        if (UdpSwitcher.closing) {
                            UdpSwitcher.listen = false;
                        }
                        while (UdpSwitcher.closing) {
                        }
                        UdpSwitcher.listen = true;
                        SharedPreferences.Editor editorEdit = UdpSwitcher.this.context.getSharedPreferences("UdpSwitcher", 0).edit();
                        editorEdit.putBoolean(UdpSwitcher.PROPERTY_SES_LISTEN, UdpSwitcher.listen);
                        editorEdit.commit();
                        UdpSwitcher.this.startListening(callbackContext);
                    }
                }).start();
            } else {
                Log.d("AtagUser", "UDP Switcher: Location permission denied");
                if (this.pendingCallbackContext != null) {
                    PluginResult pluginResult = new PluginResult(PluginResult.Status.ERROR, "Location permission is required for WiFi multicast");
                    this.pendingCallbackContext.sendPluginResult(pluginResult);
                }
            }
            // Clear pending data
            this.pendingCallbackContext = null;
        }
    }
}
