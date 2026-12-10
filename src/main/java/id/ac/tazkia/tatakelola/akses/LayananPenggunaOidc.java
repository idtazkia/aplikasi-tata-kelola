package id.ac.tazkia.tatakelola.akses;

import java.util.UUID;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;

/** Spring Security's step after Google's ID token is verified: admit or refuse ({@link LayananMasuk}). */
class LayananPenggunaOidc extends OidcUserService {

    private final LayananMasuk masuk;

    LayananPenggunaOidc(LayananMasuk masuk) {
        this.masuk = masuk;
    }

    @Override
    public OidcUser loadUser(OidcUserRequest permintaan) {
        OidcUser google = super.loadUser(permintaan);
        try {
            UUID akun = masuk.terima(new LayananMasuk.Klaim(google.getSubject(), google.getEmail(),
                Boolean.TRUE.equals(google.getEmailVerified()), google.getClaimAsString("hd")));
            return new PenggunaOidc(akun, google.getIdToken(), google.getUserInfo());
        } catch (MasukDitolak d) {
            throw new OAuth2AuthenticationException(new OAuth2Error(d.kode));
        }
    }
}
