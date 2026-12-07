SUMMARY = "OCI container image running Chromium (Ozone/Wayland) in kiosk mode"
DESCRIPTION = "Application container holding chromium-ozone-wayland from \
meta-browser plus the userspace GPU stack. It renders into the host \
compositor through a bind-mounted Wayland socket and /dev/dri. Build it \
for MACHINE = "qcom-armv8a" (kiosk-container multiconfig or \
kas/chromium-kiosk-container.yml): the generic armv8a tune runs on every \
aarch64 meta-qcom machine, so one build serves all boards."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

# container-base: IMAGE_FSTYPES = "container oci", inherit image-oci,
# NO_RECOMMENDATIONS = "1", busybox as shell.
require recipes-extended/images/container-base.bb

REQUIRED_DISTRO_FEATURES = "wayland opengl"

# The GL userspace has to match the host kernel driver. The default is Mesa
# (freedreno/msm, enabled by meta-qcom's mesa bbappend). Recommendations are
# disabled in container images, so pull in the driver and EGL ICD explicitly.
KIOSK_CONTAINER_GPU_PACKAGES ?= " \
    mesa-megadriver \
    libgbm \
    libegl-mesa \
    ${@bb.utils.contains('DISTRO_FEATURES', 'glvnd', 'libglvnd', 'libgles2-mesa', d)} \
"

KIOSK_CONTAINER_FONTS ?= " \
    fontconfig \
    ttf-dejavu-common \
    ttf-dejavu-sans \
    ttf-dejavu-sans-mono \
    ttf-dejavu-serif \
"

# Extra packages to put into the container (e.g. more fonts, locales).
KIOSK_CONTAINER_EXTRA_INSTALL ?= ""

IMAGE_INSTALL:append = " \
    chromium-kiosk-entrypoint \
    chromium-ozone-wayland \
    ca-certificates \
    ${KIOSK_CONTAINER_GPU_PACKAGES} \
    ${KIOSK_CONTAINER_FONTS} \
    ${KIOSK_CONTAINER_EXTRA_INSTALL} \
"

OCI_IMAGE_TAG = "latest"
# chromium-kiosk-container-bundle installs the oci-archive tarball
# (${IMAGE_BASENAME}-latest-oci.tar).
OCI_IMAGE_TAR_OUTPUT = "true"
OCI_IMAGE_ENTRYPOINT = "/usr/bin/chromium-kiosk-entrypoint"
OCI_IMAGE_CMD = ""
OCI_IMAGE_ENV_VARS = "KIOSK_URL=about:blank"
OCI_IMAGE_STOPSIGNAL = "SIGTERM"
