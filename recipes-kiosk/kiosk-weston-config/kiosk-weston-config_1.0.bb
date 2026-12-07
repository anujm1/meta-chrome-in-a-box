SUMMARY = "Weston kiosk-shell configuration for the Chromium kiosk"
DESCRIPTION = "Runs Weston with kiosk-shell (full screen, no panel) by \
pointing weston.service at a dedicated weston.ini through a systemd drop-in, \
without touching weston-init or meta-qcom's weston-start.sh."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = " \
    file://weston.ini \
    file://chromium-kiosk.conf \
"

S = "${UNPACKDIR}"

inherit allarch features_check

REQUIRED_DISTRO_FEATURES = "systemd wayland"

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    install -Dm 0644 ${UNPACKDIR}/weston.ini ${D}${sysconfdir}/chromium-kiosk/weston.ini
    install -d ${D}${systemd_system_unitdir}/weston.service.d
    sed -e 's,@sysconfdir@,${sysconfdir},g' ${UNPACKDIR}/chromium-kiosk.conf \
        > ${D}${systemd_system_unitdir}/weston.service.d/chromium-kiosk.conf
}

FILES:${PN} = " \
    ${sysconfdir}/chromium-kiosk/weston.ini \
    ${systemd_system_unitdir}/weston.service.d/chromium-kiosk.conf \
"
CONFFILES:${PN} = "${sysconfdir}/chromium-kiosk/weston.ini"

# kiosk-shell.so is part of the weston package (PACKAGECONFIG shell-kiosk,
# enabled by default in oe-core).
RDEPENDS:${PN} = "weston weston-init"
