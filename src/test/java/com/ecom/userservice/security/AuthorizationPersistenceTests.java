package com.ecom.userservice.security;

import com.ecom.userservice.models.Role;
import com.ecom.userservice.models.User;
import com.ecom.userservice.security.models.Authorization;
import com.ecom.userservice.security.models.Client;
import com.ecom.userservice.security.models.CustomUserDetails;
import com.ecom.userservice.security.repositories.AuthorizationRepository;
import com.ecom.userservice.security.repositories.ClientRepository;
import com.ecom.userservice.security.repositories.JpaRegisteredClientRepository;
import com.ecom.userservice.security.services.JpaOAuth2AuthorizationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthorizationPersistenceTests {
    private final RegisteredClient client = RegisteredClient.withId("client-id")
            .clientId("client")
            .clientSecret("{noop}secret")
            .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
            .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
            .redirectUri("https://example.com/callback")
            .scope("openid")
            .build();

    @Test
    void registeredClientSettingsRoundTrip() {
        ClientRepository repository = mock(ClientRepository.class);
        JpaRegisteredClientRepository clients = new JpaRegisteredClientRepository(repository);
        clients.save(client);
        ArgumentCaptor<Client> stored = ArgumentCaptor.forClass(Client.class);
        verify(repository).save(stored.capture());
        when(repository.findById(client.getId())).thenReturn(Optional.of(stored.getValue()));

        RegisteredClient restored = clients.findById(client.getId());
        assertEquals(client.getClientSettings().getSettings(), restored.getClientSettings().getSettings());
        assertEquals(client.getTokenSettings().getSettings(), restored.getTokenSettings().getSettings());
    }

    @Test
    void authorizationAndCustomPrincipalRoundTrip() {
        AuthorizationRepository repository = mock(AuthorizationRepository.class);
        RegisteredClientRepository clients = mock(RegisteredClientRepository.class);
        when(clients.findById(client.getId())).thenReturn(client);
        JpaOAuth2AuthorizationService service = new JpaOAuth2AuthorizationService(repository, clients);

        Role role = new Role();
        role.setValue("ROLE_USER");
        User user = new User();
        user.setId(42L);
        user.setEmail("user@example.com");
        user.setPassword("password");
        user.setRoles(List.of(role));
        CustomUserDetails details = new CustomUserDetails(user);
        var principal = UsernamePasswordAuthenticationToken.authenticated(details, null, details.getAuthorities());
        Instant issuedAt = Instant.parse("2025-01-01T00:00:00Z");
        OAuth2AccessToken token = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "token",
                issuedAt, issuedAt.plusSeconds(60), Set.of("openid"));
        OAuth2AuthorizationRequest request = OAuth2AuthorizationRequest.authorizationCode()
                .authorizationUri("https://example.com/oauth2/authorize")
                .clientId("client")
                .redirectUri("https://example.com/callback")
                .scope("openid")
                .build();
        OAuth2Authorization authorization = OAuth2Authorization.withRegisteredClient(client)
                .id("authorization-id")
                .principalName(user.getEmail())
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizedScopes(Set.of("openid"))
                .attribute(Principal.class.getName(), principal)
                .attribute(OAuth2AuthorizationRequest.class.getName(), request)
                .accessToken(token)
                .build();

        service.save(authorization);
        ArgumentCaptor<Authorization> stored = ArgumentCaptor.forClass(Authorization.class);
        verify(repository).save(stored.capture());
        when(repository.findById(authorization.getId())).thenReturn(Optional.of(stored.getValue()));

        OAuth2Authorization restored = service.findById(authorization.getId());
        UsernamePasswordAuthenticationToken restoredPrincipal =
                restored.getAttribute(Principal.class.getName());
        CustomUserDetails restoredDetails = assertInstanceOf(CustomUserDetails.class, restoredPrincipal.getPrincipal());
        assertEquals(42L, restoredDetails.getUserId());
        assertEquals("ROLE_USER", restoredDetails.getAuthorities().iterator().next().getAuthority());
        assertEquals(request.getClientId(),
                ((OAuth2AuthorizationRequest) restored.getAttribute(OAuth2AuthorizationRequest.class.getName())).getClientId());
        assertEquals("token", restored.getAccessToken().getToken().getTokenValue());
    }
}
