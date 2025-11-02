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
import java.util.ArrayList;
import java.util.List;
import org.apache.cordova.CallbackContext;
import org.apache.cordova.CordovaPlugin;
import org.json.JSONArray;
import org.json.JSONException;

/* loaded from: classes.dex */
public class UdpReceive extends CordovaPlugin {
    private static final int PORT = 11000;
    private static final String PROPERTY_SES_LISTEN = "busyListening";
    private static final String PROPERTY_SES_STOP = "stopListening";
    private static final int TIMEOUT_CHECK_SWITCHER_MS = 6000;
    private static final int TIMEOUT_MS = 30000;
    private static final int REQUEST_CODE_LOCATION = 1002;
    private Context context;
    private String LISTEN = "searchOnes";
    private int retries = 1;
    private List<String> devices = new ArrayList();
    private CallbackContext pendingCallbackContext;
    private String pendingSearchMode;
    private long pendingStartTime;

    @Override // org.apache.cordova.CordovaPlugin
    public boolean execute(String str, final JSONArray jSONArray, final CallbackContext callbackContext) {
        Log.d("AtagUser", "UDP Receive execute: " + str);
        this.context = this.cordova.getActivity().getApplicationContext();
        if (this.LISTEN.equals(str)) {
            // Check for location permission (required for WiFi multicast on Android 10+)
            if (!cordova.hasPermission(Manifest.permission.ACCESS_FINE_LOCATION)) {
                Log.d("AtagUser", "UDP Receive requesting ACCESS_FINE_LOCATION permission");
                // Store the callback and parameters for later use
                this.pendingCallbackContext = callbackContext;
                try {
                    this.pendingSearchMode = jSONArray.getString(0);
                } catch (JSONException e) {
                    this.pendingSearchMode = "";
                    e.printStackTrace();
                }
                this.pendingStartTime = System.currentTimeMillis();
                cordova.requestPermission(this, REQUEST_CODE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION);
                return true;
            }

            new Thread(new Runnable() { // from class: io.cordova.AtagUser.UdpReceive.1
                @Override // java.lang.Runnable
                public void run() {
                    long jCurrentTimeMillis = System.currentTimeMillis();
                    if (UdpReceive.this.checkSwitcher(jCurrentTimeMillis)) {
                        Log.d("AtagUser", "UDP Receive timeout cannot listen: UDP Switcher busy listening");
                        callbackContext.error(UdpReceive.PROPERTY_SES_LISTEN);
                    } else {
                        try {
                            UdpReceive.this.startListening(callbackContext, jSONArray.getString(0), jCurrentTimeMillis);
                        } catch (JSONException e) {
                            e.printStackTrace();
                        }
                    }
                }
            }).start();
            return true;
        }
        Log.d("AtagUser", "UDP Receive invalid action : " + str + " passed");
        return false;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public boolean checkSwitcher(long j) {
        SharedPreferences sharedPreferences = this.context.getSharedPreferences("UdpSwitcher", 0);
        Boolean boolValueOf = Boolean.valueOf(sharedPreferences.getBoolean(PROPERTY_SES_LISTEN, false));
        SharedPreferences.Editor editorEdit = sharedPreferences.edit();
        editorEdit.putBoolean(PROPERTY_SES_STOP, true);
        editorEdit.commit();
        while (boolValueOf.booleanValue() && System.currentTimeMillis() - j < 30000) {
            Log.d("AtagUser", "UDP Receive cannot listen: UDP Switcher busy listening");
            boolValueOf = Boolean.valueOf(sharedPreferences.getBoolean(PROPERTY_SES_LISTEN, false));
            editorEdit.putBoolean(PROPERTY_SES_STOP, true);
            editorEdit.commit();
        }
        return boolValueOf.booleanValue();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public void startListening(CallbackContext callbackContext, String str, long j) {
        byte[] bArr;
        byte[] bArr2;
        Log.d("AtagUser", "UDP Receive listening");
        WifiManager wifi =(WifiManager) context.getSystemService(WIFI_SERVICE);
        WifiManager.MulticastLock lock = wifi.createMulticastLock("atag");
        lock.acquire();
        try {
            DatagramSocket datagramSocket = new DatagramSocket(PORT);
            int i = 1;
            datagramSocket.setBroadcast(true);
            datagramSocket.setSoTimeout(TIMEOUT_MS);
            int i2 = 1024;
            byte[] bArr3 = new byte[1024];
            while (this.retries > 0 && System.currentTimeMillis() - j < 30000) {
                try {
                    DatagramPacket datagramPacket = new DatagramPacket(bArr3, i2);
                    datagramSocket.receive(datagramPacket);
                    String str2 = new String(datagramPacket.getData(), 0, datagramPacket.getLength());
                    Log.d("AtagUser", "UDP Receive received response " + str2);
                    String str3 = str2 + " " + datagramPacket.getAddress().getHostAddress();
                    String[] strArrSplit = str3.split("\\s+");
                    if (!strArrSplit[0].equals("ONE") && !strArrSplit[0].equals("SMART")) {
                        bArr = bArr3;
                    } else if (this.devices.size() == 0) {
                        this.devices.add(str3);
                        bArr = bArr3;
                    } else {
                        List<String> list = this.devices;
                        list.get(list.size() - i);
                        int i3 = 0;
                        boolean z = false;
                        while (i3 < this.devices.size()) {
                            if (str3.equals(this.devices.get(i3))) {
                                if (str.equals("skip_login_search_ones")) {
                                    bArr2 = bArr3;
                                    final String jsCode = "$model('currentDevice').setAtField('deviceId','" + strArrSplit[i] + "');$model('currentDevice').setAtField('deviceMode','" + strArrSplit[2].replaceAll("[\\(\\)]", "") + "');$model('currentDevice').setAtField('deviceIp','" + datagramPacket.getAddress().getHostAddress() + "');$controller('deviceCommunicationHolder').switchToDeviceComm();";
                                    cordova.getActivity().runOnUiThread(new Runnable() {
                                        @Override
                                        public void run() {
                                            webView.loadUrl("javascript:" + jsCode);
                                        }
                                    });
                                } else {
                                    bArr2 = bArr3;
                                }
                                z = true;
                            } else {
                                bArr2 = bArr3;
                            }
                            i3++;
                            bArr3 = bArr2;
                            i = 1;
                        }
                        bArr = bArr3;
                        if (!z) {
                            this.devices.add(str3);
                        }
                    }
                    bArr3 = bArr;
                    i = 1;
                    i2 = 1024;
                } catch (SocketTimeoutException unused) {
                    Log.d("AtagUser", "UDP Receive timed out");
                } finally {
                    Log.d("AtagUser", "UDP Receive releasing lock");
                    lock.release();
                }
            }
            datagramSocket.close();
            Log.d("AtagUser", "UDP Receive finished Listening");
            SharedPreferences.Editor editorEdit = this.context.getSharedPreferences("UdpSwitcher", 0).edit();
            editorEdit.putBoolean(PROPERTY_SES_STOP, false);
            editorEdit.commit();
            if (this.devices.size() > 0) {
                String str4 = "{\"found_devices\":{";
                Boolean bool = true;
                int i4 = 0;
                while (i4 < this.devices.size()) {
                    if (!bool.booleanValue()) {
                        str4 = str4 + ",";
                    }
                    String[] strArrSplit2 = this.devices.get(i4).split("\\s+");
                    str4 = ((((str4 + "\"") + strArrSplit2[1]) + "\":\"") + strArrSplit2[3]) + "\"";
                    i4++;
                    bool = false;
                }
                String str5 = str4 + "}}";
                Log.d("AtagUser", "UDP Receive result is: " + str5);
                this.devices = new ArrayList();
                callbackContext.success(str5);
                return;
            }
            callbackContext.error("No devices found for pairing");
        } catch (SocketException e) {
            callbackContext.error("No devices found for pairing");
            e.printStackTrace();
        } catch (IOException e2) {
            callbackContext.error("No devices found for pairing");
            e2.printStackTrace();
        }
    }

    @Override
    public void onRequestPermissionResult(int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode == REQUEST_CODE_LOCATION) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Log.d("AtagUser", "UDP Receive: Location permission granted, starting listener");
                // Permission granted, now start the listening process
                final CallbackContext callbackContext = this.pendingCallbackContext;
                final String searchMode = this.pendingSearchMode;
                final long startTime = this.pendingStartTime;

                new Thread(new Runnable() {
                    @Override
                    public void run() {
                        if (UdpReceive.this.checkSwitcher(startTime)) {
                            Log.d("AtagUser", "UDP Receive timeout cannot listen: UDP Switcher busy listening");
                            callbackContext.error(UdpReceive.PROPERTY_SES_LISTEN);
                        } else {
                            UdpReceive.this.startListening(callbackContext, searchMode, startTime);
                        }
                    }
                }).start();
            } else {
                Log.d("AtagUser", "UDP Receive: Location permission denied");
                if (this.pendingCallbackContext != null) {
                    this.pendingCallbackContext.error("Location permission is required for WiFi multicast");
                }
            }
            // Clear pending data
            this.pendingCallbackContext = null;
            this.pendingSearchMode = null;
        }
    }
}
