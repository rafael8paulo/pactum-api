package br.com.rpx.pactumapi.config.telegram;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Sem record: o toString gerado exporia o token. */
@ConfigurationProperties("pactum.telegram")
public class TelegramProperties {

    private final String token;
    private final String username;

    public TelegramProperties(@DefaultValue("") String token,
                              @DefaultValue("pactum_financas_bot") String username) {
        this.token = token.trim();
        this.username = username.trim();
    }

    public String getToken() {
        return token;
    }

    public String getUsername() {
        return username;
    }

    public boolean habilitado() {
        return !token.isEmpty();
    }
}
