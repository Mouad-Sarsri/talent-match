package com.backend.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import jakarta.ws.rs.NotFoundException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.keycloak.admin.client.resource.RealmResource;
import org.keycloak.admin.client.resource.RoleMappingResource;
import org.keycloak.admin.client.resource.RoleResource;
import org.keycloak.admin.client.resource.RoleScopeResource;
import org.keycloak.admin.client.resource.RolesResource;
import org.keycloak.admin.client.resource.UserResource;
import org.keycloak.admin.client.resource.UsersResource;
import org.keycloak.representations.idm.RoleRepresentation;
import org.keycloak.representations.idm.UserRepresentation;

/** Client Keycloak : la bibliothèque keycloak-admin-client est simulée (Mockito), aucun serveur n'est nécessaire. */
class KeycloakAdminClientTest {

    private static final UUID USER = UUID.randomUUID();

    RealmResource realm = mock(RealmResource.class);
    UsersResource users = mock(UsersResource.class);
    UserResource user = mock(UserResource.class);
    RolesResource roles = mock(RolesResource.class);
    RoleResource roleResource = mock(RoleResource.class);
    RoleMappingResource mappings = mock(RoleMappingResource.class);
    RoleScopeResource realmLevel = mock(RoleScopeResource.class);

    KeycloakAdminClient client;

    @BeforeEach
    void setUp() {
        client = new KeycloakAdminClient(() -> realm);
        when(realm.users()).thenReturn(users);
        when(users.get(USER.toString())).thenReturn(user);
        when(realm.roles()).thenReturn(roles);
        when(user.roles()).thenReturn(mappings);
        when(mappings.realmLevel()).thenReturn(realmLevel);
    }

    private static RoleRepresentation role(String name) {
        RoleRepresentation r = new RoleRepresentation();
        r.setId(UUID.randomUUID().toString());
        r.setName(name);
        return r;
    }

    private RoleRepresentation roleExists(String name) {
        RoleRepresentation r = role(name);
        when(roles.get(name)).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenReturn(r);
        return r;
    }

    private static UserRepresentation representation() {
        UserRepresentation u = new UserRepresentation();
        u.setEmail("a@b.ma");
        u.setEmailVerified(true);
        u.setEnabled(true);
        u.setFirstName("Aya");
        u.setLastName("B");
        u.setAttributes(Map.of("locale", List.of("fr")));
        return u;
    }

    private static WebApplicationException http(int status) {
        return new WebApplicationException(Response.status(status).build());
    }

    // ------------------------------------------------------------ attribution automatique

    @Test
    void assignsTheRoleFoundInTheRealm() {
        RoleRepresentation recruiter = roleExists("RECRUITER");

        client.assignRealmRole(USER, "RECRUITER");

        verify(realmLevel).add(List.of(recruiter));
    }

    @Test
    void neverAssignsAdminAutomatically() {
        assertThatThrownBy(() -> client.assignRealmRole(USER, "ADMIN")).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(realm);
    }

    @Test
    void failsWhenTheRoleDoesNotExistInTheRealm() {
        when(roles.get("RECRUITER")).thenReturn(roleResource);
        when(roleResource.toRepresentation()).thenThrow(new NotFoundException());

        assertThatThrownBy(() -> client.assignRealmRole(USER, "RECRUITER"))
                .isInstanceOf(KeycloakAdminException.class)
                .isNotInstanceOf(IdentityUserNotFoundException.class) // rôle absent ≠ compte absent
                .hasMessageContaining("RECRUITER");
    }

    // ------------------------------------------------------------ lecture et état

    @Test
    void getUserMapsTheRepresentation() {
        UserRepresentation rep = representation();
        rep.setEnabled(false);
        when(user.toRepresentation()).thenReturn(rep);

        assertThat(client.getUser(USER)).isEqualTo(new IdentityUser(USER, "a@b.ma", true, false, "Aya", "B"));
    }

    @Test
    void missingEnabledFieldMeansEnabled() {
        UserRepresentation rep = new UserRepresentation();
        rep.setEnabled(null);
        when(user.toRepresentation()).thenReturn(rep);

        assertThat(client.getUser(USER).enabled()).isTrue();
    }

    @Test
    void setEnabledUpdatesTheWholeRepresentationWithOnlyEnabledChanged() {
        UserRepresentation rep = representation();
        when(user.toRepresentation()).thenReturn(rep);

        client.setEnabled(USER, false);

        verify(user).update(rep);
        assertThat(rep.isEnabled()).isFalse();
        assertThat(rep.getEmail()).isEqualTo("a@b.ma");
        assertThat(rep.getAttributes()).containsKey("locale"); // rien d'autre n'est perdu
    }

    @Test
    void updateNamesKeepsOtherFields() {
        UserRepresentation rep = representation();
        when(user.toRepresentation()).thenReturn(rep);

        client.updateNames(USER, "Sara", "Alami");

        verify(user).update(rep);
        assertThat(rep.getFirstName()).isEqualTo("Sara");
        assertThat(rep.getLastName()).isEqualTo("Alami");
        assertThat(rep.getEmail()).isEqualTo("a@b.ma");
        assertThat(rep.getAttributes()).containsKey("locale");
    }

    @Test
    void logoutClosesTheSessions() {
        client.logout(USER);

        verify(user).logout();
    }

    @Test
    void passwordResetEmailRequestsTheUpdatePasswordAction() {
        client.sendPasswordResetEmail(USER);

        verify(user).executeActionsEmail(List.of("UPDATE_PASSWORD"));
    }

    // ------------------------------------------------------------ rôles

    @Test
    void businessRolesIgnoresKeycloakDefaultRoles() {
        when(realmLevel.listAll()).thenReturn(List.of(
                role("default-roles-talent-match"), role("offline_access"), role("RECRUITER")));

        assertThat(client.businessRoles(USER)).isEqualTo(Set.of("RECRUITER"));
    }

    @Test
    void anAdministratorCanGrantAdminExplicitly() {
        RoleRepresentation admin = roleExists("ADMIN");

        client.addRealmRole(USER, "ADMIN");

        verify(realmLevel).add(List.of(admin));
    }

    @Test
    void removeRealmRoleRemovesTheRoleFoundInTheRealm() {
        RoleRepresentation candidate = roleExists("CANDIDATE");

        client.removeRealmRole(USER, "CANDIDATE");

        verify(realmLevel).remove(List.of(candidate));
    }

    @Test
    void unknownRolesAreRejectedWithoutAnyCall() {
        assertThatThrownBy(() -> client.addRealmRole(USER, "SUPERUSER")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.removeRealmRole(USER, "offline_access")).isInstanceOf(IllegalArgumentException.class);
        verify(realmLevel, never()).add(anyList());
        verify(realmLevel, never()).remove(anyList());
    }

    // ------------------------------------------------------------ erreurs

    @Test
    void unknownUserIsReportedAsNotFound() {
        when(user.toRepresentation()).thenThrow(new NotFoundException());

        assertThatThrownBy(() -> client.getUser(USER)).isInstanceOf(IdentityUserNotFoundException.class);
    }

    @Test
    void keycloakServerErrorsBecomeKeycloakAdminException() {
        when(user.toRepresentation()).thenThrow(http(500));

        assertThatThrownBy(() -> client.setEnabled(USER, false))
                .isInstanceOf(KeycloakAdminException.class)
                .isNotInstanceOf(IdentityUserNotFoundException.class)
                .hasMessageContaining("HTTP 500");
    }

    @Test
    void forbiddenByKeycloakIsAnAdminException() {
        when(user.toRepresentation()).thenThrow(http(403));

        assertThatThrownBy(() -> client.getUser(USER)).isInstanceOf(KeycloakAdminException.class).hasMessageContaining("403");
    }

    @Test
    void networkFailuresBecomeKeycloakAdminException() {
        when(user.toRepresentation()).thenThrow(new ProcessingException("Connection refused"));

        assertThatThrownBy(() -> client.getUser(USER))
                .isInstanceOf(KeycloakAdminException.class)
                .hasMessageContaining("injoignable");
    }

    @Test
    void missingSecretIsReportedClearly() {
        KeycloakRealmAccess access = new KeycloakRealmAccess(
                new KeycloakProperties("http://kc", "talent-match", "talent-match-backend", " "));

        assertThatThrownBy(access::realm)
                .isInstanceOf(KeycloakAdminException.class)
                .hasMessageContaining("KEYCLOAK_BACKEND_CLIENT_SECRET");
    }
}
