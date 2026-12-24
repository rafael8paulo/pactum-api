package br.com.rpx.pactumapi.adapter.out.telegram;

import br.com.rpx.pactumapi.config.telegram.TelegramProperties;
import br.com.rpx.pactumapi.domain.port.out.BotTelegramPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class BotTelegramAdapter implements BotTelegramPort {

    private final TelegramProperties properties;

    @Override
    public boolean disponivel() {
        return properties.habilitado();
    }

    @Override
    public String linkDeConexao(String codigo) {
        return "https://t.me/" + properties.getUsername() + "?start=" + codigo;
    }
}
