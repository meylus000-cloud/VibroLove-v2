package ua.vibro;

import android.content.Context;
import android.os.Build;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.KeyStore;
import java.security.Security;
import java.security.cert.CertificateFactory;
import java.util.Collections;
import javax.net.ssl.*;
import org.conscrypt.Conscrypt;

// Старі Android не мають TLS 1.2/1.3 та нових кореневих сертифікатів
class Net {
    private static SSLSocketFactory factory;

    static HttpURLConnection open(Context context, String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        if (Build.VERSION.SDK_INT < 26) ((HttpsURLConnection) c).setSSLSocketFactory(factory(context));
        return c;
    }

    private static synchronized SSLSocketFactory factory(Context context) throws Exception {
        if (factory != null) return factory;
        KeyStore store = KeyStore.getInstance(KeyStore.getDefaultType());
        store.load(null, null);
        KeyStore system = KeyStore.getInstance("AndroidCAStore");
        system.load(null, null);
        for (String alias : Collections.list(system.aliases()))
            store.setCertificateEntry(alias, system.getCertificate(alias));
        int[] extra = {R.raw.isrg_root_x1, R.raw.isrg_root_x2};
        for (int id : extra) {
            try (InputStream in = context.getResources().openRawResource(id)) {
                store.setCertificateEntry("extra" + id,
                        CertificateFactory.getInstance("X.509").generateCertificate(in));
            } catch (java.security.cert.CertificateException | IOException e) {
                // старий Android може не читати деякі типи сертифікатів
            }
        }
        TrustManagerFactory trust = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        trust.init(store);
        java.security.Provider provider = Conscrypt.newProvider();
        Security.addProvider(provider);
        SSLContext ssl = SSLContext.getInstance("TLS", provider);
        ssl.init(null, trust.getTrustManagers(), null);
        factory = ssl.getSocketFactory();
        return factory;
    }
}
