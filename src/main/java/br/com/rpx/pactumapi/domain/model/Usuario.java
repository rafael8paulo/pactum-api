package br.com.rpx.pactumapi.domain.model;

import java.util.Locale;
import java.util.UUID;

public record Usuario(
        UUID id,
        String nome,
        String email,
        String senha
) {
    /** E-mail sem espaços nas pontas e em minúsculas: é assim que é gravado e procurado. */
    public static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }
}
