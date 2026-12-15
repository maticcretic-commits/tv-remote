package dev.mytv.remote.androidLib;

import java.io.File;

public class AndroidRemoteContext {

    // DIAG PATCH (c): default service name is "atvremote" (the documented
    // polo value and the single-variable experiment's service name). The
    // vendored default service-name string is not used anywhere in
    // this build.
    private String serviceName = "atvremote";

    private String clientName = getDeviceName();

    // NOTE (My TV Remote): no default file. TvRemoteManager.init() MUST call
    // configureKeyStoreFile(new File(context.getFilesDir(), "androidtv.keystore"))
    // before connecting. A relative Paths.get(...) path does not resolve to
    // writable app storage on Android.
    private File keyStoreFile = null;

    private char[] keyStorePass = "KeyStore_Password".toCharArray();

    private static volatile AndroidRemoteContext instance;


    private AndroidRemoteContext() {

    }

    public static AndroidRemoteContext getInstance() {
        AndroidRemoteContext result = instance;
        if (result != null) {
            return result;
        }
        synchronized (AndroidRemoteContext.class) {
            if (instance == null) {
                instance = new AndroidRemoteContext();
            }
            return instance;
        }
    }


    private String getDeviceName() {
        String manufacturer = android.os.Build.MANUFACTURER;
        String model = android.os.Build.MODEL;

        if (model != null && model.startsWith(manufacturer)) {
            return capitalize(model);
        } else {
            return capitalize(manufacturer) + " " + model;
        }
    }

    private String capitalize(String str) {
        if (str == null || str.length() == 0) return "";
        char first = str.charAt(0);
        if (Character.isUpperCase(first)) return str;
        return Character.toUpperCase(first) + str.substring(1);
    }

    /** Set the pairing keystore file, e.g. new File(context.getFilesDir(),
     * "androidtv.keystore"). Must be called before first connect(). */
    public void configureKeyStoreFile(File file) {
        this.keyStoreFile = file;
    }

    public String getServiceName() {
        return serviceName;
    }

    public void setServiceName(String serviceName) {
        this.serviceName = serviceName;
    }

    public String getClientName() {
        return clientName;
    }

    public void setClientName(String clientName) {
        this.clientName = clientName;
    }

    public File getKeyStoreFile() {
        return keyStoreFile;
    }

    public void setKeyStoreFile(File keyStoreFile) {
        this.keyStoreFile = keyStoreFile;
    }

    public char[] getKeyStorePass() {
        return keyStorePass;
    }

    public void setKeyStorePass(char[] keyStorePass) {
        this.keyStorePass = keyStorePass;
    }


}
