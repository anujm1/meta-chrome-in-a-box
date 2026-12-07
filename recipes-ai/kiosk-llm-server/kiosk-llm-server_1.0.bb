SUMMARY = "Local LLM chat service shown by the Chromium kiosk"
DESCRIPTION = "Runs llama-server from meta-ai's llama-cpp as a systemd service \
on 127.0.0.1 and serves a small, self-contained chat page from the same \
origin. The kiosk container reaches it over the host network."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

SRC_URI = " \
    file://index.html \
    file://kiosk-llm-server.default \
    file://kiosk-llm-server.service \
"

S = "${UNPACKDIR}"

inherit allarch systemd

# Path of the model on the target; kiosk-llm-model installs it there.
KIOSK_LLM_MODEL_PATH ?= "${datadir}/kiosk-llm/models/model.gguf"

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    install -Dm 0644 ${UNPACKDIR}/index.html ${D}${datadir}/kiosk-llm/www/index.html

    install -d ${D}${sysconfdir}/default
    sed -e 's,@MODEL@,${KIOSK_LLM_MODEL_PATH},g' \
        ${UNPACKDIR}/kiosk-llm-server.default > ${D}${sysconfdir}/default/kiosk-llm-server

    install -d ${D}${systemd_system_unitdir}
    sed -e 's,@sysconfdir@,${sysconfdir},g' \
        -e 's,@datadir@,${datadir},g' \
        -e 's,@bindir@,${bindir},g' \
        ${UNPACKDIR}/kiosk-llm-server.service > ${D}${systemd_system_unitdir}/kiosk-llm-server.service
}

SYSTEMD_SERVICE:${PN} = "kiosk-llm-server.service"

FILES:${PN} += "${datadir}/kiosk-llm/www"
CONFFILES:${PN} = "${sysconfdir}/default/kiosk-llm-server"

# llama-server is packaged in llama-cpp (meta-ai).
RDEPENDS:${PN} = "llama-cpp"
RRECOMMENDS:${PN} = "kiosk-llm-model"
