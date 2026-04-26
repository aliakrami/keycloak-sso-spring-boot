package ir.aliakrami.sso.model;

import lombok.Builder;
import lombok.Data;

import java.util.Collection;

@Data
@Builder
public class UserProfile {
    private String subject;
    private String username;
    private String email;
    private String firstName;
    private String lastName;
    private Collection<String> roles;
    private Collection<String> scopes;
}
