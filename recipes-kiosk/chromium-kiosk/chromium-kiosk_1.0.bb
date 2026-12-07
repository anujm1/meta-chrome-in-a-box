SUMMARY = "Run the Chromium kiosk container on the host"
DESCRIPTION = "Imports the Chromium kiosk container image into podman \
storage on boot (from the archive shipped by chromium-kiosk-container-bundle, \
an OCI directory, or a registry) and runs it as a systemd service on top of \
Weston. Contains only scripts and config, so it is the same for every machine."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = " \
    file://chromium-kiosk.default \
    file://chromium-kiosk-import \
    file://chromium-kiosk-run \
    file://chromium-kiosk.service \
"

S = "${UNPACKDIR}"

inherit allarch systemd

# Default image source, any skopeo source. Can be changed on the target in
# /etc/default/chromium-kiosk. The default is the archive installed by
# chromium-kiosk-container-bundle.
KIOSK_IMAGE_SOURCE ?= "oci-archive:${datadir}/chromium-kiosk/chromium-kiosk-container.oci.tar:latest"
# Name of the image in podman storage.
KIOSK_IMAGE_REF ?= "localhost/chromium-kiosk:latest"

# Page shown by the kiosk. Defaults to the chat UI of kiosk-llm-server.
KIOSK_URL ?= "http://127.0.0.1:8080/"

WESTON_USER ??= "weston"

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    install -d ${D}${libexecdir}/chromium-kiosk
    for f in chromium-kiosk-import chromium-kiosk-run; do
        sed -e 's,@IMAGE_SOURCE@,${KIOSK_IMAGE_SOURCE},g' \
            -e 's,@IMAGE_REF@,${KIOSK_IMAGE_REF},g' \
            ${UNPACKDIR}/$f > ${D}${libexecdir}/chromium-kiosk/$f
        chmod 0755 ${D}${libexecdir}/chromium-kiosk/$f
    done

    install -d ${D}${sysconfdir}/default
    sed -e 's,@KIOSK_URL@,${KIOSK_URL},g' \
        -e 's,@WESTON_USER@,${WESTON_USER},g' \
        -e 's,@IMAGE_SOURCE@,${KIOSK_IMAGE_SOURCE},g' \
        -e 's,@IMAGE_REF@,${KIOSK_IMAGE_REF},g' \
        ${UNPACKDIR}/chromium-kiosk.default > ${D}${sysconfdir}/default/chromium-kiosk

    install -d ${D}${systemd_system_unitdir}
    sed -e 's,@sysconfdir@,${sysconfdir},g' \
        -e 's,@libexecdir@,${libexecdir},g' \
        -e 's,@bindir@,${bindir},g' \
        ${UNPACKDIR}/chromium-kiosk.service > ${D}${systemd_system_unitdir}/chromium-kiosk.service
}
do_install[vardeps] += "KIOSK_URL KIOSK_IMAGE_SOURCE KIOSK_IMAGE_REF WESTON_USER"

SYSTEMD_SERVICE:${PN} = "chromium-kiosk.service"

CONFFILES:${PN} = "${sysconfdir}/default/chromium-kiosk"

RDEPENDS:${PN} = " \
    podman \
    skopeo \
    weston-init \
    kiosk-weston-config \
"
