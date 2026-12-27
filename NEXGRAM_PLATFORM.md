# NEXGRAM Platform

This document defines the production direction for the NEXGRAM Android fork.

## 1. Telegram sign-in

NEXGRAM keeps Telegram's native MTProto sign-in flow. The fork must use its own Telegram API application credentials from https://my.telegram.org, not copied credentials or placeholder values.

Required build inputs:
- TELEGRAM_API_ID
- TELEGRAM_API_HASH

These values must be injected through the build environment or local untracked configuration. Never commit them to the repository or paste them into chat. GitHub Actions should read them from repository Actions secrets. Until configured, a production login build is not ready.

The Android app must continue to use Telegram's official MTProto protocol and must not collect or proxy users' login codes or 2FA passwords through NEXGRAM servers.

## 2. NEXGRAM backend

The backend is a separate service from Telegram's infrastructure. Telegram continues to carry ordinary cloud chats; NEXGRAM's service stores only NEXGRAM-specific features:
- NEX wallet ledger and balances;
- NFT-like collectible ownership and collections;
- profile verification and NEXGRAM roles;
- admin audit events;
- separate test and production environments.

No real-money deposits, withdrawals, crypto conversion, or marketplace trading are part of the first release. NEX is an in-app points balance only.

## 3. Identity and authorization

A Telegram numeric user ID is the stable account key. A username is not an authorization credential because it can change.

The backend must only accept identity assertions from a trusted authentication bridge. It must not trust a Telegram user ID supplied directly by the Android client. Admin roles are checked server-side against an environment-specific allowlist, and every privileged action is written to an append-only audit log.

Do not store Telegram login codes, 2FA passwords, MTProto auth keys, or API credentials on the NEXGRAM backend.

## 4. Wallet rules

- Store balances as integer NEX units.
- Record every credit/debit in an append-only ledger.
- Enforce sufficient funds and idempotency on the server.
- Never accept a client-provided resulting balance.
- Show transfer fees before confirmation (initial fee can be zero).
- Test and production ledgers must never share records.

## 5. NFT rules

The first version uses centrally managed digital collectibles, not blockchain tokens:
- collections and item definitions;
- unique ownership records;
- rarity metadata;
- profile display/equip state;
- admin grants and revocations with audit records.

## 6. Environments

Use distinct backend deployments and databases for test and production. Test data must never be copied into production automatically. Production admin access must be explicitly configured by the project owner.

## 7. Release blockers

Before calling a build production-ready:
1. Configure the project's own Telegram API ID and API hash as build secrets.
2. Configure and deploy the NEXGRAM backend.
3. Configure the trusted identity bridge and admin allowlist.
4. Run sign-in, wallet concurrency, authorization, and environment-isolation tests.
5. Sign release APKs with a private release keystore that is not committed to Git.

The current repository is an Android fork; adding this document does not mean the backend or wallet is already deployed.
