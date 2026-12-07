SUMMARY = "GGUF model used by kiosk-llm-server"
DESCRIPTION = "Fetches a single GGUF model for llama.cpp and installs it as \
${datadir}/kiosk-llm/models/model.gguf. The model, its checksum and its \
license are configurable from local.conf / kas."

# Defaults: Qwen2.5 0.5B Instruct, Q4_K_M (~400 MB), Apache-2.0.
KIOSK_LLM_MODEL_URI ?= "https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF/resolve/main/qwen2.5-0.5b-instruct-q4_k_m.gguf"
# BitBake verifies the download against this. When overriding the URI with a
# remote model, set this too (sha256sum <file>.gguf, or the "SHA256" field on
# the file's Hugging Face page). Not needed for file:// URIs.
KIOSK_LLM_MODEL_SHA256 ?= "74a4da8c9fdbcd15bd1f6d01d621410d31c6fc00986f5eb687824e7b93d7a9db"
KIOSK_LLM_MODEL_LICENSE ?= "Apache-2.0"
KIOSK_LLM_MODEL_LICENSE_MD5 ?= "89aea4e17d99a7cacdbeed46a0096b10"

LICENSE = "${KIOSK_LLM_MODEL_LICENSE}"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/${KIOSK_LLM_MODEL_LICENSE};md5=${KIOSK_LLM_MODEL_LICENSE_MD5}"

KIOSK_LLM_MODEL_FILE = "${@os.path.basename(d.getVar('KIOSK_LLM_MODEL_URI').split(';')[0])}"

SRC_URI = "${KIOSK_LLM_MODEL_URI};name=model"
SRC_URI[model.sha256sum] = "${KIOSK_LLM_MODEL_SHA256}"

python __anonymous() {
    uri = d.getVar('KIOSK_LLM_MODEL_URI') or ''
    if not uri.startswith('file://') and not d.getVar('KIOSK_LLM_MODEL_SHA256'):
        raise bb.parse.SkipRecipe(
            "KIOSK_LLM_MODEL_SHA256 is not set for %s. Set it in local.conf/kas, "
            "or set KIOSK_LLM_ENABLE = \"0\" to build the kiosk without the local LLM." % uri)
}

inherit allarch

S = "${UNPACKDIR}"

do_configure[noexec] = "1"
do_compile[noexec] = "1"

do_install() {
    install -Dm 0644 ${UNPACKDIR}/${KIOSK_LLM_MODEL_FILE} \
        ${D}${datadir}/kiosk-llm/models/${KIOSK_LLM_MODEL_FILE}
    if [ "${KIOSK_LLM_MODEL_FILE}" != "model.gguf" ]; then
        ln -s ${KIOSK_LLM_MODEL_FILE} ${D}${datadir}/kiosk-llm/models/model.gguf
    fi
}

FILES:${PN} = "${datadir}/kiosk-llm/models"

INHIBIT_PACKAGE_STRIP = "1"
INHIBIT_PACKAGE_DEBUG_SPLIT = "1"
