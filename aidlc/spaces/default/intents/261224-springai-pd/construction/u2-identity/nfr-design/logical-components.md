# Logical Components: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `functional-spec` (account endpoints) and `components.md` (Identity component).

## Component: Identity (U1-owned, U2-consuming)
U2 consumes U1's Identity component through contract C5 (TokenService: issue, validate, revoke, currentCaller) and contract C6 (AdministratorCheck: requireAdministrator). U2 does not own any logical component; it reuses U1's TokenService, UserStore, and SecurityConfig.

## Interfaces
- **TokenService** (C5, owned by U1): issue, validate, revoke tokens; currentCaller from token claims
- **AdministratorCheck** (C6, owned by U2): requireAdministrator(Caller) — checks the caller is an Administrator
