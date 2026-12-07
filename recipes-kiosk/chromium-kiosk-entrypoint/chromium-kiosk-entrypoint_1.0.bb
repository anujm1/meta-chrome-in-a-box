SUMMARY = "Entrypoint that starts Chromium in kiosk mode inside the kiosk container"
DESCRIPTION = "Installed into the chromium-kiosk-container OCI image. Starts \
chromium-ozone-wayland in kiosk mode against a Wayland socket bind-mounted \
from the host."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = "file://chromium-kiosk-entrypoint"

S = "${UNPACKDIR}"

inherit allarch

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    install -Dm 0755 ${UNPACKDIR}/chromium-kiosk-entrypoint ${D}${bindir}/chromium-kiosk-entrypoint
}

# wget and sh come from busybox, which container-base installs.
RDEPENDS:${PN} = "chromium-ozone-wayland busybox"
