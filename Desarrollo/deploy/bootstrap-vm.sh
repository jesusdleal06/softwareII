#!/usr/bin/env bash
#
# One-time, idempotent bootstrap for the Azure Linux VM that runs the API.
# Run as root once (sudo ./bootstrap-vm.sh); re-running it is safe.
#
# It does NOT create the Azure resources. Follow Desarrollo/docs/despliegue-azure.md
# for the VM, PostgreSQL Flexible Server and network security group. This script
# only prepares the guest OS:
#   - Docker Engine + Compose plugin
#   - /opt/agendapro and its state directory
#   - a 1 GB swap file (the VM has 1 GB RAM)
#   - ufw allowing only SSH/HTTP/HTTPS
#   - unattended security upgrades
set -euo pipefail

if [ "$(id -u)" -ne 0 ]; then
	printf 'This script must run as root (sudo).\n' >&2
	exit 1
fi

APP_DIR="${APP_DIR:-/opt/agendapro}"
SWAP_SIZE="${SWAP_SIZE:-1G}"
DEFAULT_IMAGE="ghcr.io/jesusdleal06/softwareii/api"
DEPLOY_USER="${SUDO_USER:-root}"

export DEBIAN_FRONTEND=noninteractive

apt-get update
apt-get install -y --no-install-recommends \
	ca-certificates curl gnupg ufw unattended-upgrades

# --- Docker Engine + Compose plugin (official repository) ------------------
if ! command -v docker > /dev/null 2>&1; then
	install -m 0755 -d /etc/apt/keyrings
	curl -fsSL https://download.docker.com/linux/ubuntu/gpg \
		-o /etc/apt/keyrings/docker.asc
	chmod a+r /etc/apt/keyrings/docker.asc

	# shellcheck disable=SC1091
	. /etc/os-release
	printf 'deb [arch=%s signed-by=/etc/apt/keyrings/docker.asc] https://download.docker.com/linux/ubuntu %s stable\n' \
		"$(dpkg --print-architecture)" "${VERSION_CODENAME}" \
		> /etc/apt/sources.list.d/docker.list

	apt-get update
	apt-get install -y --no-install-recommends \
		docker-ce docker-ce-cli containerd.io \
		docker-buildx-plugin docker-compose-plugin
fi

if ! docker compose version > /dev/null 2>&1; then
	printf 'Docker Compose plugin is not available; check the Docker install.\n' >&2
	exit 1
fi

if [ "$DEPLOY_USER" != "root" ] && id "$DEPLOY_USER" > /dev/null 2>&1; then
	usermod -aG docker "$DEPLOY_USER"
fi

# --- Application directory and initial files -------------------------------
install -d -m 0750 -o "$DEPLOY_USER" -g "$DEPLOY_USER" \
	"$APP_DIR" "$APP_DIR/state"

if [ ! -f "$APP_DIR/.env" ]; then
	(
		umask 077
		{
			printf '# Compose interpolation values read by deploy.sh (docker compose --env-file).\n'
			printf 'API_IMAGE=%s\n' "$DEFAULT_IMAGE"
			printf '# Public hostname served by Caddy, e.g. api.example.com (DNS must point here).\n'
			printf 'API_DOMAIN=\n'
			printf '# Managed automatically by deploy.sh.\n'
			printf 'API_TAG=\n'
		} > "$APP_DIR/.env"
	)
fi

if [ ! -f "$APP_DIR/api.env" ]; then
	(
		umask 077
		printf '# Application secrets read by the api container. Fill every value;\n'
		printf '# see Desarrollo/deploy/api.env.example for the full list.\n'
	) > "$APP_DIR/api.env"
fi

chown "$DEPLOY_USER:$DEPLOY_USER" "$APP_DIR/.env" "$APP_DIR/api.env"
chmod 600 "$APP_DIR/.env" "$APP_DIR/api.env"

# --- Swap file (idempotent) ------------------------------------------------
if ! swapon --show --noheadings | grep -q .; then
	if [ ! -f /swapfile ]; then
		if ! fallocate -l "$SWAP_SIZE" /swapfile 2> /dev/null; then
			dd if=/dev/zero of=/swapfile bs=1M count=1024 status=none
		fi
		chmod 600 /swapfile
		mkswap /swapfile > /dev/null
	fi
	swapon /swapfile
	if ! grep -q '^/swapfile ' /etc/fstab; then
		printf '/swapfile none swap sw 0 0\n' >> /etc/fstab
	fi
fi

# --- Firewall: SSH, HTTP and HTTPS only ------------------------------------
ufw --force default deny incoming
ufw --force default allow outgoing
ufw allow 22/tcp
ufw allow 80/tcp
ufw allow 443/tcp
ufw --force enable

# --- Unattended security upgrades -----------------------------------------
systemctl enable --now unattended-upgrades

printf '\nBootstrap complete.\n'
printf 'Next: fill %s/api.env and %s/.env (API_IMAGE, API_DOMAIN), then run deploy.sh <tag>.\n' \
	"$APP_DIR" "$APP_DIR"
printf 'Make sure the Azure NSG also allows inbound 22, 80 and 443.\n'
