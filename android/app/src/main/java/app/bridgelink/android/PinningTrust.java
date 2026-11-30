package app.bridgelink.android;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;

import javax.net.ssl.X509TrustManager;

import app.bridgelink.android.protocol.LinkFailure;
import app.bridgelink.android.protocol.MacBook;

/** Trusts only the pinned Mac certificate (or a Mac saved in macTokens). Moved out of LinkCore unchanged. */
final class PinningTrust implements X509TrustManager {
    private final android.content.Context context;

    PinningTrust(android.content.Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void checkClientTrusted(X509Certificate[] chain, String auth) throws CertificateException {
        throw new CertificateException("This phone does not accept a client certificate.");
    }

    @Override
    public void checkServerTrusted(X509Certificate[] chain, String auth) throws CertificateException {
        if (chain == null || chain.length == 0) throw new CertificateException("No certificate");
        String fp = fingerprint(chain[0]);
        android.content.SharedPreferences prefs = Prefs.open(context);
        String pinned = prefs.getString("fp", "");
        if (MacBook.known(prefs.getString("macTokens", ""), fp)) {
            return;
        }
        if (pinned == null || pinned.isEmpty()) {
            // The handshake may finish so a match code can be shown. The fingerprint is not saved
            // until the QR proof or the confirmed match code says this is the Mac.
            return;
        }
        if (!MessageDigest.isEqual(pinned.getBytes(StandardCharsets.UTF_8), fp.getBytes(StandardCharsets.UTF_8))) {
            throw new CertificateException(new LinkFailure(LinkFailure.Kind.KEY_CHANGED, LinkFailure.message(LinkFailure.Kind.KEY_CHANGED)));
        }
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
        return new X509Certificate[0];
    }

    static String fingerprint(X509Certificate certificate) throws CertificateException {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(certificate.getEncoded());
            StringBuilder builder = new StringBuilder();
            for (byte value : digest) builder.append(String.format("%02x", value));
            return builder.toString();
        } catch (Exception error) {
            throw new CertificateException(error);
        }
    }
}
