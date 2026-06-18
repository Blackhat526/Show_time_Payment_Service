package com.showtime.payment_service.config;


import com.showtime.payment_service.constants.AppConstants;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ configuration for Payment Service.
 *
 * Exchange: showtime.exchange (Direct — same as Booking Service)
 * Payment publishes TO:
 *   payment.success  → consumed by Booking + Notification
 *   payment.failed   → consumed by Notification
 *
 * Note: The exchange is declared here too — RabbitMQ is idempotent
 * on exchange/queue creation (same config = no error).
 */
@Configuration
public class RabbitMQConfig {

    @Bean
    public DirectExchange showtimeExchange() {
        return new DirectExchange(
                AppConstants.EXCHANGE_NAME, true, false);
    }

    @Bean
    public DirectExchange deadLetterExchange() {
        return new DirectExchange("showtime.dlx", true, false);
    }

    // ── Payment Success Queue ──

    @Bean
    public Queue paymentSuccessQueue() {
        return QueueBuilder
                .durable("payment.success.queue")
                .withArgument("x-dead-letter-exchange", "showtime.dlx")
                .withArgument("x-dead-letter-routing-key",
                        "showtime.dead.letter")
                .withArgument("x-message-ttl", 86400000)
                .build();
    }

    @Bean
    public Binding paymentSuccessBinding() {
        return BindingBuilder
                .bind(paymentSuccessQueue())
                .to(showtimeExchange())
                .with(AppConstants.PAYMENT_SUCCESS_ROUTING);
    }

    // ── Payment Failed Queue ──

    @Bean
    public Queue paymentFailedQueue() {
        return QueueBuilder
                .durable("payment.failed.queue")
                .withArgument("x-dead-letter-exchange", "showtime.dlx")
                .withArgument("x-dead-letter-routing-key",
                        "showtime.dead.letter")
                .withArgument("x-message-ttl", 86400000)
                .build();
    }

    @Bean
    public Binding paymentFailedBinding() {
        return BindingBuilder
                .bind(paymentFailedQueue())
                .to(showtimeExchange())
                .with(AppConstants.PAYMENT_FAILED_ROUTING);
    }

    // ── Message Converter ──

    @Bean
    public MessageConverter messageConverter() {
        return new Jackson2JsonMessageConverter();
    }

    @Bean
    public RabbitTemplate rabbitTemplate(
            ConnectionFactory connectionFactory) {
        RabbitTemplate template = new RabbitTemplate(connectionFactory);
        template.setMessageConverter(messageConverter());
        return template;
    }
}