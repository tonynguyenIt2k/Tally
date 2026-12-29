# Tally Firestore Security Specification

## Data Invariants
1. Every document under `/users/{userId}` belongs strictly to `userId` (`request.auth.uid == userId`).
2. PII (`email`) is strictly isolated to the owner (`get`/`update` require `isOwner(userId)`). No collection-wide or public reads exist.
3. All write operations require `isSignedIn() && request.auth.token.email_verified == true`.
4. All document IDs (`userId`, `transactionId`, `billId`) must match `^[a-zA-Z0-9_\-]+$` and be `<= 128` chars.
5. `uid`, `ownerId`, and `createdAt` are immutable after creation; `createdAt` and `updatedAt` must equal `request.time`.
6. No shadow/ghost fields are allowed (`hasAll` + `hasOnly` on create, `affectedKeys().hasOnly(...)` on update).

## Adversarial Test Cases ("Dirty Dozen")
1. **Unauthenticated read of `/users/u1`** -> `PERMISSION_DENIED`
2. **Cross-user PII read (`/users/u2` by `u1`)** -> `PERMISSION_DENIED`
3. **Unverified email write (`email_verified: false`)** -> `PERMISSION_DENIED`
4. **Shadow field on profile create (`isAdmin: true`)** -> `PERMISSION_DENIED`
5. **Owner spoofing on transaction create (`ownerId: "victim"`)** -> `PERMISSION_DENIED`
6. **Negative or zero transaction amount (`amount: -50000`)** -> `PERMISSION_DENIED`
7. **Oversized transaction title (`title` > 120 chars)** -> `PERMISSION_DENIED`
8. **Malformed date string (`date: "2026/12/29"`)** -> `PERMISSION_DENIED`
9. **Client-forged timestamp (`createdAt: 2020-01-01T00:00:00Z`)** -> `PERMISSION_DENIED`
10. **ID poisoning (`transactionId` with spaces or > 128 chars)** -> `PERMISSION_DENIED`
11. **Immutable field mutation on profile update (changing `uid` or `createdAt`)** -> `PERMISSION_DENIED`
12. **Bill update value poisoning (`isPaid: "yes"` instead of boolean)** -> `PERMISSION_DENIED`
