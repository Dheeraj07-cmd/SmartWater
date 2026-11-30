package com.codecrew.smartwater.notification.config;

import com.codecrew.smartwater.common.security.JwtTokenProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class WebSocketAuthChannelInterceptor implements ChannelInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(WebSocketAuthChannelInterceptor.class);

    private final JwtTokenProvider tokenProvider;

    public WebSocketAuthChannelInterceptor(JwtTokenProvider tokenProvider) {
        this.tokenProvider = tokenProvider;
    }

    @Override
    public Message<?> preSend(@NonNull Message<?> message, @NonNull MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);

        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String authHeader = accessor.getFirstNativeHeader("Authorization");
            if (!StringUtils.hasText(authHeader)) {
                authHeader = accessor.getFirstNativeHeader("authorization");
            }

            if (!StringUtils.hasText(authHeader) || !authHeader.startsWith("Bearer ")) {
                logger.warn("Rejected STOMP CONNECT: missing Authorization Bearer header");
                throw new MessagingException("Unauthorized: valid JWT Bearer token is required");
            }

            String token = authHeader.substring(7).trim();
            if (!tokenProvider.validateToken(token)) {
                logger.warn("Rejected STOMP CONNECT: invalid or expired JWT");
                throw new MessagingException("Unauthorized: invalid or expired JWT token");
            }

            String username = tokenProvider.getUsernameFromJwt(token);
            String roles = tokenProvider.getRolesFromJwt(token);

            List<SimpleGrantedAuthority> authorities = List.of();
            if (StringUtils.hasText(roles)) {
                authorities = Arrays.stream(roles.split(","))
                        .map(String::trim)
                        .filter(r -> !r.isEmpty())
                        .map(SimpleGrantedAuthority::new)
                        .collect(Collectors.toList());
            }

            UsernamePasswordAuthenticationToken user =
                    new UsernamePasswordAuthenticationToken(username, null, authorities);
            accessor.setUser(user);
            logger.info("Authenticated WebSocket STOMP session for user: {}", username);
        }

        return message;
    }
}