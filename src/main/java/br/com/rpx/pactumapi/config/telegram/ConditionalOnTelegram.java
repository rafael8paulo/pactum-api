package br.com.rpx.pactumapi.config.telegram;

import org.springframework.context.annotation.Conditional;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** O bean só existe quando há token do bot configurado. */
@Target({ElementType.TYPE, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
@Conditional(TelegramHabilitado.class)
public @interface ConditionalOnTelegram {
}
