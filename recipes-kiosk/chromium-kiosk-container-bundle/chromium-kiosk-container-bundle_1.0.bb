SUMMARY = "Chromium kiosk container image, shipped as an OCI archive"
DESCRIPTION = "Puts the chromium-kiosk-container OCI archive into the host \
rootfs, where chromium-kiosk imports it into podman storage on boot. The \
archive is built once for the generic qcom-armv8a machine (via the \
kiosk-container multiconfig) or fetched prebuilt, and is shared by all \
aarch64 meta-qcom machines."
LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

# The archive holds aarch64 binaries built for the armv8a-crc tune.
COMPATIBLE_HOST = "aarch64.*-linux"
PACKAGE_ARCH = "${TUNE_PKGARCH}"

# Where the archive comes from, in order of preference:
#
# 1. A prebuilt archive (for example from kas/chromium-kiosk-container.yml,
#    or your own build server). Remote URIs need the SHA256:
#      KIOSK_CONTAINER_ARCHIVE_URI = "https://example.com/chromium-kiosk-container-latest-oci.tar"
#      KIOSK_CONTAINER_ARCHIVE_SHA256 = "<sha256>"
#    or a local file:
#      KIOSK_CONTAINER_ARCHIVE_URI = "file:///path/to/chromium-kiosk-container-latest-oci.tar"
#
# 2. The kiosk-container multiconfig, if it is in BBMULTICONFIG:
#      BBMULTICONFIG += "kiosk-container"
KIOSK_CONTAINER_ARCHIVE_URI ?= ""
KIOSK_CONTAINER_ARCHIVE_SHA256 ?= ""

KIOSK_CONTAINER_MC ?= "kiosk-container"
KIOSK_CONTAINER_IMAGE ?= "chromium-kiosk-container"
KIOSK_CONTAINER_MACHINE ?= "qcom-armv8a"
# Must match TMPDIR in conf/multiconfig/${KIOSK_CONTAINER_MC}.conf.
KIOSK_CONTAINER_DEPLOY_DIR ?= "${TOPDIR}/tmp-${KIOSK_CONTAINER_MC}/deploy/images/${KIOSK_CONTAINER_MACHINE}"

KIOSK_CONTAINER_ARCHIVE_NAME = "chromium-kiosk-container.oci.tar"
KIOSK_CONTAINER_ARCHIVE_DIR = "${datadir}/chromium-kiosk"

S = "${UNPACKDIR}"

python __anonymous() {
    uri = d.getVar('KIOSK_CONTAINER_ARCHIVE_URI')
    if uri:
        params = ';unpack=0'
        if not uri.startswith('file://'):
            sha = d.getVar('KIOSK_CONTAINER_ARCHIVE_SHA256')
            if not sha:
                raise bb.parse.SkipRecipe(
                    "KIOSK_CONTAINER_ARCHIVE_URI is remote but KIOSK_CONTAINER_ARCHIVE_SHA256 is not set")
            params += ';sha256sum=%s' % sha
        d.appendVar('SRC_URI', ' %s%s' % (uri, params))
        d.setVar('KIOSK_CONTAINER_ARCHIVE_SRC',
                 '${UNPACKDIR}/' + os.path.basename(bb.fetch2.decodeurl(uri)[2]))
        return

    mc = d.getVar('KIOSK_CONTAINER_MC')
    if mc in (d.getVar('BBMULTICONFIG') or '').split():
        # Build the container in the multiconfig before installing it here.
        d.appendVarFlag('do_install', 'mcdepends',
            ' mc::%s:%s:do_image_complete' % (mc, d.getVar('KIOSK_CONTAINER_IMAGE')))
        d.setVar('KIOSK_CONTAINER_ARCHIVE_SRC',
                 '${KIOSK_CONTAINER_DEPLOY_DIR}/${KIOSK_CONTAINER_IMAGE}-latest-oci.tar')
        return

    raise bb.parse.SkipRecipe(
        "no container source: add BBMULTICONFIG += \"%s\" or set KIOSK_CONTAINER_ARCHIVE_URI" % mc)
}

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    src="${KIOSK_CONTAINER_ARCHIVE_SRC}"
    if [ ! -f "$src" ]; then
        bbfatal "container archive not found at $src"
    fi
    # Sanity check: an oci-archive has index.json at the top level.
    if ! tar -tf "$src" index.json >/dev/null 2>&1 && ! tar -tf "$src" ./index.json >/dev/null 2>&1; then
        bbfatal "$src is not an OCI archive (no index.json)"
    fi
    install -d ${D}${KIOSK_CONTAINER_ARCHIVE_DIR}
    install -m 0644 "$(readlink -f "$src")" ${D}${KIOSK_CONTAINER_ARCHIVE_DIR}/${KIOSK_CONTAINER_ARCHIVE_NAME}
}
do_install[vardeps] += "KIOSK_CONTAINER_ARCHIVE_SRC"

FILES:${PN} = "${KIOSK_CONTAINER_ARCHIVE_DIR}/${KIOSK_CONTAINER_ARCHIVE_NAME}"

# A tarball of prebuilt target binaries: nothing to strip, split or scan.
INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"
INHIBIT_DEFAULT_DEPS = "1"

RDEPENDS:${PN} = "chromium-kiosk"
