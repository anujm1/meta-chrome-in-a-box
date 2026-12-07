SUMMARY = "Qualcomm Weston kiosk image: Chromium in a container showing a local LLM"
DESCRIPTION = "Host image for meta-qcom machines. Weston runs with \
kiosk-shell, Chromium runs inside a podman container (chromium-kiosk-container), \
and, when KIOSK_LLM_ENABLE = '1', llama.cpp from meta-ai serves a local \
chat UI that the kiosk shows."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

inherit core-image features_check

REQUIRED_DISTRO_FEATURES = "wayland opengl systemd seccomp ipv6"

IMAGE_FEATURES += "weston"

# Show the LLM chat page served by kiosk-llm-server (meta-ai llama-cpp).
# Set to "0" to build a plain browser kiosk and point KIOSK_URL elsewhere
# (KIOSK_URL lives in /etc/default/chromium-kiosk, set by the chromium-kiosk recipe).
KIOSK_LLM_ENABLE ?= "1"

# Ship the container image in the rootfs (chromium-kiosk-container-bundle,
# built once for qcom-armv8a via the kiosk-container multiconfig or fetched
# prebuilt). Set to "0" to pull it from a registry at boot instead
# (KIOSK_IMAGE_SOURCE:pn-chromium-kiosk = "docker://...").
KIOSK_EMBED_CONTAINER ?= "1"

KIOSK_CONTAINER_ENGINE ?= "podman ${@d.getVar('VIRTUAL-RUNTIME_container_runtime') or 'crun'}"

CORE_IMAGE_EXTRA_INSTALL += " \
    weston \
    weston-init \
    kiosk-weston-config \
    chromium-kiosk \
    ${@'chromium-kiosk-container-bundle' if d.getVar('KIOSK_EMBED_CONTAINER') == '1' else ''} \
    ${KIOSK_CONTAINER_ENGINE} \
    ${@'kiosk-llm-server kiosk-llm-model' if d.getVar('KIOSK_LLM_ENABLE') == '1' else ''} \
"

SYSTEMD_DEFAULT_TARGET = "graphical.target"

# Leave room for the unpacked image in /var/lib/containers after the
# first-boot import (on top of the archive in /usr/share/chromium-kiosk,
# if embedded).
IMAGE_ROOTFS_EXTRA_SPACE:append = " + 1048576"
