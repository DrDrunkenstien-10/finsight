# Finsight

A self-hosted personal finance manager for India. It tracks income, spending and savings across bank accounts and cash, and imports Google Pay statements. Your data stays on your own computer or server.

Version 1 is still in development. You can install it, but expect changes and keep [backups](#backups). The full specification is in the [requirements](docs/requirements/REQUIREMENTS.md).

Choose where to run it:

- **[On your computer](#install-on-a-computer)** (Windows, macOS or Linux): simplest, but you can open it only on that computer.
- **[On a server](#install-on-a-server)**: needs a domain name, and works from any device over HTTPS.

Each install is for one person, with one login.

## Install on a computer

1. Install [Docker Desktop](https://docs.docker.com/desktop/) on Windows or macOS, or [Docker Engine](https://docs.docker.com/engine/install/) 25 or later on Linux. Also install [Git](https://git-scm.com/downloads). On Windows and macOS, start Docker Desktop before you continue.

2. Download and start Finsight. The first start builds the app and takes several minutes.

   ```bash
   git clone https://github.com/DrDrunkenstien-10/finsight.git
   cd finsight
   docker compose up -d
   ```

3. Find the setup code in the log. It looks like `Setup code: ABCD-EFGH-JKMN`.

   ```bash
   docker compose logs app
   ```

4. Open <http://localhost:8080> and enter the setup code with the username and password you want.

On Linux, if Docker reports "permission denied", put `sudo` before the `docker` commands.

Finsight starts again whenever Docker does. If port 8080 is already in use, [choose another one](#settings).

## Install on a server

You need:

- a Linux server with at least 1 GB of RAM, and an account on it that can use `sudo`
- a domain name, such as `finsight.example.com`

The commands below are for Ubuntu and Debian.

1. **Point the domain at the server.** At your DNS provider, add an `A` record with the server's IPv4 address. Add an `AAAA` record only if the server also has a working IPv6 address.

2. **Secure the server.** Work through the [hardening checklist](#server-hardening-checklist), at least as far as the firewall.

3. **Add swap space if the server has less than 2 GB of RAM.** Without it, building the app can run out of memory.

   ```bash
   sudo fallocate -l 2G /swapfile
   sudo chmod 600 /swapfile
   sudo mkswap /swapfile
   sudo swapon /swapfile
   echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
   ```

   `free -h` should now show 2 GB of swap.

4. **Install Git and Docker.** Run `sudo apt install git`, then follow Docker's instructions for [Docker Engine](https://docs.docker.com/engine/install/) (25 or later). They include Docker Compose.

5. **Download Finsight.**

   ```bash
   git clone https://github.com/DrDrunkenstien-10/finsight.git
   cd finsight
   ```

6. **Create a file named `.env`** in that folder, with your own domain:

   ```
   COMPOSE_PROFILES=https
   DOMAIN=finsight.example.com
   ```

7. **Start it.** The first start builds the app, which can take a long time on a small server.

   ```bash
   sudo docker compose up -d
   ```

8. **Find the setup code** in the log:

   ```bash
   sudo docker compose logs app
   ```

9. **Open `https://` followed by your domain** and enter the setup code with the username and password you want. The bundled web server, Caddy, gets and renews the HTTPS certificate by itself.

If the page doesn't open, run `sudo docker compose logs caddy`. The usual causes are a domain that doesn't point to the server yet, or a firewall that blocks port 80 or 443.

On a phone, you can then install Finsight as an app: use **Add to Home Screen** in Safari on an iPhone, or **Install app** in Chrome on Android.

### Using your own reverse proxy

Leave `COMPOSE_PROFILES` and `DOMAIN` out of `.env`, and forward HTTPS traffic to `127.0.0.1:8080`. The proxy must:

- run on the same machine
- set the `X-Forwarded-For` and `X-Forwarded-Proto` headers itself, replacing any that the client sent

### Phone access without a public server

A private VPN that provides HTTPS lets your own devices reach Finsight on your computer without opening it to the internet. For example, install [Tailscale](https://tailscale.com/docs/features/tailscale-serve) on the computer and the phone, then use Tailscale Serve to share port 8080. The computer must be on whenever you use the app.

## Server hardening checklist

Do this on any server that is reachable from the internet. Keep your current SSH session open until you have checked that a new one works, so that a mistake can't lock you out.

- [ ] **Sign in with SSH keys only.** First check that you can sign in with a key. If you can't yet, run `ssh-copy-id user@server` on your own computer. Then turn off passwords on the server:

  ```bash
  printf 'PasswordAuthentication no\nKbdInteractiveAuthentication no\nPermitRootLogin prohibit-password\n' | sudo tee /etc/ssh/sshd_config.d/00-hardening.conf
  sudo sshd -t && sudo systemctl restart ssh
  sudo sshd -T | grep -i '^passwordauthentication'
  ```

  The last command should print `passwordauthentication no`. Open a second SSH session to check that you can still sign in.

- [ ] **Allow only ports 22, 80 and 443 through the firewall.** If SSH uses another port, allow that one instead of 22, or you will be locked out.

  ```bash
  sudo apt install ufw
  sudo ufw default deny incoming
  sudo ufw allow 22/tcp
  sudo ufw allow 80/tcp
  sudo ufw allow 443
  sudo ufw enable
  sudo ufw status
  ```

  If your hosting provider has its own firewall, allow the same ports there.

- [ ] **Keep the app's own port private.** Ports that Docker publishes bypass `ufw`, so never remove `127.0.0.1` from `docker-compose.yml`. To check, open `http://` followed by your domain and `:8080` from another device: it should not load.

- [ ] **Install security updates automatically.**

  ```bash
  sudo apt install unattended-upgrades
  sudo dpkg-reconfigure -plow unattended-upgrades
  ```

  Choose **Yes**. Restart the server when an update asks for it: the file `/var/run/reboot-required` exists when one is needed.

- [ ] **Update Docker, Caddy and Finsight about once a month.** Automatic updates don't cover them. Run `sudo apt update && sudo apt upgrade`, then the commands in [Update](#update).

- [ ] **Keep backups somewhere other than the server.** [Download one](#backups) regularly, and after every large change. Once in a while, check that it restores on a separate install, such as one on your computer. Restoring replaces everything in that install.

- [ ] **Use a long, unique password for Finsight.** At least 12 characters are required. A password manager can create one.

## Backups

In Finsight, open **Settings** and choose **Download backup**. You get one file with all your accounts, categories and transactions, but not your login. It isn't encrypted, so keep it somewhere safe.

To restore, choose the file on the same page. Restoring replaces everything in the app.

Your data is in a Docker volume, which survives restarts and updates. **`docker compose down -v` deletes it permanently.** Without `-v`, `docker compose down` is safe.

## Update

Download a backup first. Then run these in the `finsight` folder, with `sudo` if you needed it to install:

```bash
git pull
docker compose pull --ignore-buildable
docker compose build --pull
docker compose up -d
```

## Settings

All settings are optional on a computer. Put them in a file named `.env` next to `docker-compose.yml`, one per line, such as `PORT=8081`. Then run `docker compose up -d` again.

| Setting | Purpose | Default |
|---|---|---|
| `PORT` | Port on this machine where the app opens | `8080` |
| `COMPOSE_PROFILES` | Set to `https` to run the bundled Caddy | Not set |
| `DOMAIN` | Your domain name; required with `https` | Not set |
| `TZ` | Time zone, which decides when a new day and month start | `Asia/Kolkata` |
| `SESSION_TIMEOUT` | How long you stay signed in without activity, unless you chose **Remember me** | `30m` |

## Setup code

While no user exists, the app writes a one-time setup code to its log each time it starts. It stops a stranger from claiming a new install. If the app restarts before you finish setup, use the newest code.

## Forgotten password

Run this on the computer or server the app runs on, in the folder with `docker-compose.yml`:

```bash
docker compose exec app reset-password
```

It asks for a new password and shows your username. The app can keep running; everyone who was signed in has to sign in again.
