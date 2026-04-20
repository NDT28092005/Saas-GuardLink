package com.affiliate.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;

@Configuration
public class RabbitMQConfig {

    public static final String CLICK_QUEUE = "click-queue";
    public static final String CLICK_EXCHANGE = "click-exchange";
    public static final String CLICK_ROUTING_KEY = "click.routing.key";

    public static final String CONVERSION_QUEUE = "conversion-queue";
    public static final String CONVERSION_EXCHANGE = "conversion-exchange";
    public static final String CONVERSION_ROUTING_KEY = "conversion.routing.key";

    public static final String SHOPEE_SCRAPER_QUEUE = "shopee-scraper-queue";
    public static final String SHOPEE_SCRAPER_EXCHANGE = "shopee-scraper-exchange";
    public static final String SHOPEE_SCRAPER_ROUTING_KEY = "shopee.scraper.key";
    public static final String SHOPEE_SCRAPER_DLX = "shopee-scraper-dlx";
    public static final String SHOPEE_SCRAPER_DLQ = "shopee-scraper-dlq";

    @Bean
    public Queue clickQueue() {
        return new Queue(CLICK_QUEUE, true); // durable = true
    }

    @Bean
    public DirectExchange clickExchange() {
        return new DirectExchange(CLICK_EXCHANGE);
    }

    @Bean
    public Binding binding(Queue clickQueue, DirectExchange clickExchange) {
        return BindingBuilder.bind(clickQueue).to(clickExchange).with(CLICK_ROUTING_KEY);
    }

    @Bean
    public Queue conversionQueue() {
        return new Queue(CONVERSION_QUEUE, true);
    }

    @Bean
    public DirectExchange conversionExchange() {
        return new DirectExchange(CONVERSION_EXCHANGE);
    }

    @Bean
    public Binding conversionBinding(Queue conversionQueue, DirectExchange conversionExchange) {
        return BindingBuilder.bind(conversionQueue).to(conversionExchange).with(CONVERSION_ROUTING_KEY);
    }

    // Shopee Scraper Queue with DLQ support
    @Bean
    public Queue shopeeScraperQueue() {
        return org.springframework.amqp.core.QueueBuilder.durable(SHOPEE_SCRAPER_QUEUE)
                .withArgument("x-dead-letter-exchange", SHOPEE_SCRAPER_DLX)
                .withArgument("x-dead-letter-routing-key", "dlq")
                .build();
    }

    @Bean
    public DirectExchange shopeeScraperExchange() {
        return new DirectExchange(SHOPEE_SCRAPER_EXCHANGE);
    }

    @Bean
    public Binding shopeeScraperBinding(Queue shopeeScraperQueue, DirectExchange shopeeScraperExchange) {
        return BindingBuilder.bind(shopeeScraperQueue).to(shopeeScraperExchange).with(SHOPEE_SCRAPER_ROUTING_KEY);
    }

    // Dead Letter Queue setup
    @Bean
    public Queue shopeeScraperDLQ() {
        return new Queue(SHOPEE_SCRAPER_DLQ, true);
    }

    @Bean
    public DirectExchange shopeeScraperDLX() {
        return new DirectExchange(SHOPEE_SCRAPER_DLX);
    }

    @Bean
    public Binding shopeeScraperDLQBinding(Queue shopeeScraperDLQ, DirectExchange shopeeScraperDLX) {
        return BindingBuilder.bind(shopeeScraperDLQ).to(shopeeScraperDLX).with("dlq");
    }

    @Bean
    public MessageConverter jsonMessageConverter() {
        ObjectMapper objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
        return new Jackson2JsonMessageConverter(objectMapper);
    }
}
