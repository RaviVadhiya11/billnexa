package in.pixelfire.billnexa;

import android.content.Context;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** Encrypted rotating Supabase refresh token, excluded from Android backups. */
final class SessionVault {
    private static final String ALIAS="billnexa_cloud_session_v1";
    private final AtomicFile file;
    SessionVault(Context c){file=new AtomicFile(new File(c.getNoBackupFilesDir(),"cloud-session.v1"));}
    private SecretKey key(boolean create)throws Exception{
        KeyStore ks=KeyStore.getInstance("AndroidKeyStore");ks.load(null);
        java.security.Key existing=ks.getKey(ALIAS,null);
        if(existing instanceof SecretKey)return (SecretKey)existing;
        if(!create)throw new IOException("Session key unavailable");
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).setRandomizedEncryptionRequired(true).build());
        return gen.generateKey();
    }
    synchronized void save(String refresh,String owner)throws Exception{
        JSONObject j=new JSONObject();j.put("refresh",refresh);j.put("owner",owner);j.put("project",BuildConfig.CLOUD_URL);
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key(true));
        byte[] iv=cipher.getIV(),encrypted=cipher.doFinal(j.toString().getBytes(StandardCharsets.UTF_8));
        FileOutputStream out=file.startWrite();
        try{out.write(iv.length);out.write(iv);out.write(encrypted);file.finishWrite(out);}
        catch(Exception e){file.failWrite(out);throw e;}
    }
    synchronized JSONObject load()throws Exception{
        if(!file.getBaseFile().exists())return null;
        byte[] raw=file.readFully();if(raw.length<30||raw.length>65536||raw[0]!=12)throw new IOException("Invalid saved session");
        Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,raw,1,12));
        JSONObject j=new JSONObject(new String(cipher.doFinal(raw,13,raw.length-13),StandardCharsets.UTF_8));
        if(!BuildConfig.CLOUD_URL.equals(j.optString("project"))||j.optString("refresh").isEmpty()||!j.optString("owner").matches("[0-9a-fA-F-]{36}"))throw new IOException("Saved session invalid");
        return j;
    }
    synchronized void clear(){file.delete();}
}
