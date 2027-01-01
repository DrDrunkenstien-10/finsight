# Finsight

A self-hosted personal finance manager for India. It is under development and not ready to install yet; see the [requirements](docs/requirements/REQUIREMENTS.md).

## First sign-in

While no user exists, the app writes a one-time setup code to its log each time it starts:

```
Setup code: ABCD-EFGH-JKMN
```

Open the app and enter the code with the username and password you want. If you restart the app before finishing, use the newest code.

## Forgotten password

Run this on the computer or server the app runs on, in the folder with `docker-compose.yml`:

```bash
docker compose exec app reset-password
```

It asks for a new password and shows your username. The app can keep running; everyone who was signed in has to sign in again.
