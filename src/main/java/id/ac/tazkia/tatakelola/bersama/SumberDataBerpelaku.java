package id.ac.tazkia.tatakelola.bersama;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.springframework.stereotype.Component;

/**
 * Wraps the application's DataSource so that every connection taken from the pool carries the
 * acting account ({@link Pelaku}) in the setting {@code tatakelola.akun}, read by the default of
 * {@code dibuat_oleh} and by {@link Pelaku#UBAH}. A pooled connection is reused by other threads, so the setting is written
 * on every borrow: an empty value when no actor is set, which is no account id, so the write is refused.
 */
@Component
class SumberDataBerpelaku implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(Object bean, String nama) {
        if (bean instanceof DataSource ds && !(bean instanceof Berpelaku)) {
            return new Berpelaku(ds);
        }
        return bean;
    }

    static final class Berpelaku extends DelegatingDataSource {

        Berpelaku(DataSource asli) {
            super(asli);
        }

        @Override
        public Connection getConnection() throws SQLException {
            return tandai(super.getConnection());
        }

        @Override
        public Connection getConnection(String pengguna, String sandi) throws SQLException {
            return tandai(super.getConnection(pengguna, sandi));
        }

        private static Connection tandai(Connection c) throws SQLException {
            try (PreparedStatement s = c.prepareStatement("select set_config('tatakelola.akun', ?, false)")) {
                s.setString(1, Pelaku.saatIni().map(UUID::toString).orElse(""));
                s.execute();
                return c;
            } catch (SQLException e) {
                c.close();
                throw e;
            }
        }
    }
}
