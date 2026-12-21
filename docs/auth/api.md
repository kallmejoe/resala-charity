# Auth API Reference — Resala Charity System

**Status:** Implemented  
**Last verified:** Mon Dec 07 2026  
**Package:** `com.resala.auth`

---

## 1. `Role` (enum)

```java
package com.resala.auth;

public enum Role {
    ADMIN,   // full access to all modules
    USER     // limited access (view events, register, donate, own profile)
}
```

---

## 2. `User` (model)

Stand-alone user account. Not yet linked to `Volunteer` or `Donor`.

```java
package com.resala.auth;

public class User {
    private long id;
    private String username;
    private String email;
    private String passwordHash;
    private Role role;
    private boolean active;
    private String createdAt;

    // constructors, getters, setters
}
```

### Fields

| Field | Type | Notes |
|-------|------|-------|
| `id` | `long` | Database primary key |
| `username` | `String` | Login identifier |
| `email` | `String` | |
| `passwordHash` | `String` | Hashed (plaintext for demo) |
| `role` | `Role` | `ADMIN` or `USER` |
| `active` | `boolean` | Soft-disable flag |
| `createdAt` | `String` | ISO-8601 timestamp |

---

## 3. `PasswordHasher` (interface)

Pluggable password hashing. Demo implementation is a no-op/trivial hash; swap for bcrypt/PBKDF2 later.

```java
package com.resala.auth;

public interface PasswordHasher {
    String hash(String plainPassword);
    boolean verify(String plainPassword, String storedHash);
}
```

### Demo implementation (`SimplePasswordHasher`)

For this demo only — stores/compares plaintext. Replace before production.

```java
public class SimplePasswordHasher implements PasswordHasher {
    @Override
    public String hash(String plainPassword) {
        return plainPassword; // NOT secure — demo only
    }
    @Override
    public boolean verify(String plainPassword, String storedHash) {
        return plainPassword.equals(storedHash);
    }
}
```

---

## 4. `AuthError` (enum)

```java
package com.resala.auth;

public enum AuthError {
    INVALID_CREDENTIALS,  // wrong username or password
    USERNAME_TAKEN,       // registration: username already exists
    EMAIL_TAKEN,          // registration: email already exists
    ACCOUNT_INACTIVE,     // user account is disabled
    USER_NOT_FOUND,       // username does not exist
    ACCESS_DENIED         // missing authentication or required role
}
```

---

## 5. `AuthException`

```java
package com.resala.auth;

public class AuthException extends RuntimeException {
    private final AuthError error;
    public AuthException(AuthError error, String message) { ... }
    public AuthError error() { return error; }
}
```

---

## 6. `AuthService`

```java
package com.resala.auth;

public class AuthService {

    public AuthService(Connection conn) { this(conn, new SimplePasswordHasher()); }
    public AuthService(Connection conn, PasswordHasher hasher) { ... }

    /** Authenticate and set the current user in SecurityContext. */
    public User login(String username, String password) throws AuthException;

    /** Create a new user account. Throws if username/email taken. */
    public User register(String username, String email, String password, Role role) throws AuthException;

    /** Change the password for the given user (after verifying old password). */
    public void changePassword(long userId, String oldPassword, String newPassword) throws AuthException;

    /** Clear the SecurityContext (logout). */
    public void logout();

    /** Look up a user by username. */
    public Optional<User> findByUsername(String username);

    /** Convenience: true if SecurityContext has a current user. */
    public boolean isAuthenticated();
}
```

### Behavior notes

- `login` verifies credentials via `PasswordHasher.verify`, checks `active`, then calls `SecurityContext.getInstance().setCurrentUser(user)`.
- `register` checks `username` and `email` uniqueness, hashes the password, inserts the row, and returns the new `User` (with generated `id`).
- `changePassword` verifies `oldPassword` before storing the new hash.

---

## 7. `SecurityContext` (singleton session holder)

```java
package com.resala.auth;

public class SecurityContext {

    private static SecurityContext instance;
    private User currentUser;

    public static synchronized SecurityContext getInstance() { ... }

    public User getCurrentUser();            // null if not logged in
    public void setCurrentUser(User user);   // called by AuthService after login
    public void clear();                     // logout

    public boolean hasRole(Role role);       // true if currentUser != null && currentUser.getRole() == role
    public boolean isAdmin();                // hasRole(Role.ADMIN)
    public boolean isUser();                 // hasRole(Role.USER)
    public boolean isAuthenticated();        // getCurrentUser() != null
    public void requireAuthenticated();      // throws AuthException(ACCESS_DENIED) if not logged in
    public void requireAdmin();              // throws AuthException(ACCESS_DENIED) if not ADMIN
}
```

### Usage in controllers

```java
// Guard a mutating operation
if (!SecurityContext.getInstance().isAdmin()) {
    throw new AuthException(AuthError.ACCESS_DENIED, "Admins only");
}

User current = SecurityContext.getInstance().getCurrentUser();
```

---

## 8. Example usage

### Login (console or GUI)

```java
AuthService auth = new AuthService(conn);
try {
    User user = auth.login("admin", "admin");
    System.out.println("Logged in as " + user.getUsername() + " (" + user.getRole() + ")");
} catch (AuthException e) {
    System.out.println("Login failed: " + e.getError());
}
```

### Register

```java
User user = auth.register("alice", "alice@resala.local", "secret123", Role.USER);
```

### Logout

```java
auth.logout();
// or
SecurityContext.getInstance().clear();
```

### Role check in a controller

```java
public void deleteBeneficiary(long id) {
    if (!SecurityContext.getInstance().isAdmin()) {
        throw new AuthException(AuthError.ACCESS_DENIED, "Admins only");
    }
    beneficiaryService.delete(id);
}
```

---

## 9. Related docs

- `docs/auth/auth-design.md` — full design (flows, architecture, matrix)
- `docs/auth/schema.md` — `users` table + migration
- `diagrams/merged/class-diagram.mermaid` — class diagram (AGENTS.md diagram rule)
