package com.shop.SweetStory.common.config;

import com.shop.SweetStory.common.security.JwtService;
import io.jsonwebtoken.Claims;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.net.HttpCookie;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private static final String AUTH_COOKIE_NAME = "access_token";
    private static final String ATTR_EMAIL = "ws_email";
    private static final String ATTR_USER_ID = "ws_user_id";
    private static final String ATTR_IS_ADMIN = "ws_is_admin";

    private final JwtService jwtService;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            JwtService jwtService,
            @Value("${app.cors.allowed-origins:http://localhost:3000,http://localhost:5173,https://sweetstory-sigma.vercel.app}") List<String> allowedOrigins
    ) {
        this.jwtService = jwtService;
        this.allowedOrigins = allowedOrigins.toArray(String[]::new);
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic", "/queue");
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(allowedOrigins)
                .addInterceptors(jwtCookieHandshakeInterceptor());
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthAndSubscriptionInterceptor());
    }

    private HandshakeInterceptor jwtCookieHandshakeInterceptor() {
        return new HandshakeInterceptor() {
            @Override
            public boolean beforeHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Map<String, Object> attributes
            ) {
                String token = extractAccessToken(request);
                if (token == null || token.isBlank()) {
                    return false;
                }

                try {
                    Claims claims = jwtService.parseAndValidate(token);
                    String email = claims.getSubject();
                    if (email == null || email.isBlank()) {
                        return false;
                    }

                    Object rawUserId = claims.get("userId");
                    Long userId = parseUserId(rawUserId);
                    boolean isAdmin = Boolean.TRUE.equals(claims.get("is_admin", Boolean.class));

                    attributes.put(ATTR_EMAIL, email);
                    if (userId != null) {
                        attributes.put(ATTR_USER_ID, userId);
                    }
                    attributes.put(ATTR_IS_ADMIN, isAdmin);
                    return true;
                } catch (Exception ex) {
                    return false;
                }
            }

            @Override
            public void afterHandshake(
                    ServerHttpRequest request,
                    ServerHttpResponse response,
                    WebSocketHandler wsHandler,
                    Exception exception
            ) {
            }
        };
    }

    private ChannelInterceptor stompAuthAndSubscriptionInterceptor() {
        return new ChannelInterceptor() {
            @Override
            public Message<?> preSend(Message<?> message, MessageChannel channel) {
                StompHeaderAccessor accessor =
                        MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
                if (accessor == null) {
                    return message;
                }

                StompCommand command = accessor.getCommand();
                Map<String, Object> sessionAttributes = accessor.getSessionAttributes();

                if (StompCommand.CONNECT.equals(command)) {
                    Authentication auth = buildAuthentication(sessionAttributes);
                    if (auth == null) {
                        throw new AccessDeniedException("Unauthenticated STOMP connection");
                    }
                    accessor.setUser(auth);
                } else if (StompCommand.SUBSCRIBE.equals(command)) {
                    Authentication auth = resolveAuthentication(accessor, sessionAttributes);
                    if (auth == null || !auth.isAuthenticated()) {
                        throw new AccessDeniedException("Unauthenticated STOMP subscription");
                    }

                    String destination = accessor.getDestination();
                    if (destination != null && destination.startsWith("/topic/admin.chats")) {
                        boolean hasAdminRole = auth.getAuthorities().stream()
                                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
                        if (!hasAdminRole) {
                            throw new AccessDeniedException("Admin role required for /topic/admin.chats");
                        }
                    }
                }

                return message;
            }
        };
    }

    private Authentication buildAuthentication(Map<String, Object> sessionAttributes) {
        if (sessionAttributes == null) {
            return null;
        }
        Object emailObj = sessionAttributes.get(ATTR_EMAIL);
        if (!(emailObj instanceof String email) || email.isBlank()) {
            return null;
        }

        boolean isAdmin = Boolean.TRUE.equals(sessionAttributes.get(ATTR_IS_ADMIN));
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_USER"));
        if (isAdmin) {
            authorities.add(new SimpleGrantedAuthority("ROLE_ADMIN"));
        }

        UsernamePasswordAuthenticationToken authentication =
                new UsernamePasswordAuthenticationToken(email, null, authorities);

        Object userIdObj = sessionAttributes.get(ATTR_USER_ID);
        if (userIdObj != null) {
            authentication.setDetails(userIdObj);
        }
        return authentication;
    }

    private Authentication resolveAuthentication(
            StompHeaderAccessor accessor,
            Map<String, Object> sessionAttributes
    ) {
        if (accessor.getUser() instanceof Authentication auth) {
            return auth;
        }
        return buildAuthentication(sessionAttributes);
    }

    private String extractAccessToken(ServerHttpRequest request) {
        if (request instanceof ServletServerHttpRequest servletRequest) {
            HttpServletRequest httpRequest = servletRequest.getServletRequest();
            Cookie[] cookies = httpRequest.getCookies();
            if (cookies != null) {
                for (Cookie cookie : cookies) {
                    if (AUTH_COOKIE_NAME.equals(cookie.getName())) {
                        return cookie.getValue();
                    }
                }
            }
        }

        List<String> cookieHeaders = request.getHeaders().get("Cookie");
        if (cookieHeaders != null) {
            for (String header : cookieHeaders) {
                for (HttpCookie cookie : HttpCookie.parse(header)) {
                    if (AUTH_COOKIE_NAME.equals(cookie.getName())) {
                        return cookie.getValue();
                    }
                }
            }
        }
        return null;
    }

    private Long parseUserId(Object rawUserId) {
        if (rawUserId == null) {
            return null;
        }
        if (rawUserId instanceof Integer i) {
            return i.longValue();
        }
        if (rawUserId instanceof Long l) {
            return l;
        }
        try {
            return Long.parseLong(String.valueOf(rawUserId));
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}