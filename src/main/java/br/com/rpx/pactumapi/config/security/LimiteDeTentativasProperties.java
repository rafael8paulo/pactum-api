package br.com.rpx.pactumapi.config.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

@ConfigurationProperties("pactum.limite")
public record LimiteDeTentativasProperties(
        @DefaultValue("5") int loginPorEmail,
        @DefaultValue("20") int loginPorEndereco,
        @DefaultValue("15m") Duration janelaLogin,
        @DefaultValue("5") int cadastroPorEndereco,
        @DefaultValue("1h") Duration janelaCadastro
) {}
