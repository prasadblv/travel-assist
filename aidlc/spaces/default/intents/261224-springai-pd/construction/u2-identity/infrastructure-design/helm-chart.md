# Helm Chart: U2 Identity

> Unit: `u2-identity` (Bolt B2). Built from `infrastructure-design.md` (no new settings). U2 adds no Helm chart settings, secrets, environment variables, database migrations, or container changes.

| Area | Change | Reason |
|---|---|---|
| Helm chart values | None | U2 needs no new setting, key, port, or route |
| Secrets | None | No new key needed; fixture passwords use U1's variables |
| Environment variables | None | As above |
| Database migration | None | `app_user`'s existing unique constraints serve AC1.1.4 |
| Container image (`Dockerfile`) | None | No new dependency |
| Public routes (ingress) | None | The Account view is inside `/chat` (BR1.31); no new public address |
