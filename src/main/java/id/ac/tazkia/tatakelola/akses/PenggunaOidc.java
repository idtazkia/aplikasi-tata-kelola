package id.ac.tazkia.tatakelola.akses;

import java.util.List;
import java.util.UUID;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.OidcUserInfo;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

/**
 * The principal kept in the session after an admitted sign-in: the Google identity and the
 * account it was linked to. It carries no authorities; they are computed on every request
 * ({@link FilterPengguna}, ACC-10).
 */
class PenggunaOidc extends DefaultOidcUser {

    private final UUID akunId;

    PenggunaOidc(UUID akunId, OidcIdToken token, OidcUserInfo info) {
        super(List.of(), token, info);
        this.akunId = akunId;
    }

    UUID akunId() {
        return akunId;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof PenggunaOidc p && p.akunId.equals(akunId) && super.equals(o);
    }

    @Override
    public int hashCode() {
        return akunId.hashCode();
    }
}
