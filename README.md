# meta-chrome-in-a-box

A Yocto/OpenEmbedded layer that builds a kiosk image for Qualcomm boards:
Chromium runs full screen **inside a podman container** on top of Weston
(kiosk-shell). By default it shows a chat page for a local LLM served by
llama.cpp from meta-ai.

The container is built **once**, for meta-qcom's generic `qcom-armv8a`
machine (`armv8a-crc` tune). It does not depend on the board, so the same
archive works on every aarch64 meta-qcom machine. Only the small host image
is built per board.

```
 host (qcom-chromium-kiosk-image, any aarch64 meta-qcom machine)
 ┌──────────────────────────────────────────────────────────────────────┐
 │ weston.service (kiosk-shell)  ── /run/wayland-0 ──┐                  │
 │                                                   │ bind mount       │
 │ chromium-kiosk.service                            ▼                  │
 │   podman run chromium-kiosk-container  ┌─────────────────────────┐   │
 │     --device /dev/dri, --network=host  │ chromium-ozone-wayland  │   │
 │     read-only rootfs, caps dropped     │ --kiosk  KIOSK_URL      │   │
 │                                        └───────────┬─────────────┘   │
 │ kiosk-llm-server.service                           │ http://127.0.0.1:8080
 │   llama-server (meta-ai llama-cpp) ◄───────────────┘                 │
 │   + /usr/share/kiosk-llm/www/index.html                              │
 └──────────────────────────────────────────────────────────────────────┘
```

## Layer dependencies

| Layer | Used for |
|-------|----------|
| openembedded-core, meta-openembedded/meta-oe | base system, fonts |
| meta-qcom | machine, kernel, Mesa/freedreno, Weston DRM setup |
| meta-browser/meta-chromium | `chromium-ozone-wayland` |
| meta-ai | `llama-cpp` (`llama-server`) |
| meta-virtualization | `image-oci` (builds the container), podman, skopeo, crun |
| meta-qcom-distro (recommended) | `qcom-distro` (systemd, wayland, virtualization, glvnd) |

`LAYERSERIES_COMPAT` is `blacksail`, matching meta-qcom and meta-ai.

## Recipes

| Recipe | Where it runs | What it does |
|--------|---------------|--------------|
| `chromium-kiosk-container` (image) | build, `qcom-armv8a` | OCI image: Chromium, Mesa driver/EGL, fonts, CA certs, entrypoint |
| `chromium-kiosk-entrypoint` | container | Waits for `KIOSK_URL`, starts `chromium --kiosk …` |
| `chromium-kiosk` | host (allarch) | Imports the image from `KIOSK_IMAGE_SOURCE` into podman storage on boot (only when it changed) and runs it from `chromium-kiosk.service` |
| `chromium-kiosk-container-bundle` | host | Installs the container archive as `/usr/share/chromium-kiosk/chromium-kiosk-container.oci.tar`, taken from the `kiosk-container` multiconfig or a prebuilt `KIOSK_CONTAINER_ARCHIVE_URI` |
| `kiosk-weston-config` | host | Drop-in that points weston.service at `/etc/chromium-kiosk/weston.ini` (`shell=kiosk-shell.so`, no idle, no VT switching). meta-qcom's `weston-start.sh` stays in place |
| `kiosk-llm-server` | host | `llama-server` on 127.0.0.1:8080 plus a self-contained chat page (`--path`) |
| `kiosk-llm-model` | host | Fetches one GGUF model (default: Qwen2.5-0.5B-Instruct Q4_K_M) |
| `qcom-chromium-kiosk-image` (image) | — | The host image that puts it all together |

## Build

### Host image, container built in the same run (multiconfig)

```sh
kas build meta-chrome-in-a-box/kas/chromium-kiosk.yml:meta-chrome-in-a-box/kas/machine/rb3gen2-core-kit.yml
```

`kas/chromium-kiosk.yml` sets `BBMULTICONFIG += "kiosk-container"`.
`conf/multiconfig/kiosk-container.conf` builds `chromium-kiosk-container`
with `MACHINE = "qcom-armv8a"` in `build/tmp-kiosk-container/`, using
`linux-dummy` so that no kernel is built. The board's own build in
`build/tmp/` never builds Chromium. If you then build another board in the
same build directory, the container is already done and only the host image
gets built:

```sh
kas build meta-chrome-in-a-box/kas/chromium-kiosk.yml:meta-chrome-in-a-box/kas/machine/iq-9075-evk.yml
```

Other machine files are in `kas/machine/`. Any 64-bit meta-qcom machine with
a GPU and display works.

### Container only, shipped separately

```sh
kas build meta-chrome-in-a-box/kas/chromium-kiosk-container.yml
# -> build/tmp/deploy/images/qcom-armv8a/chromium-kiosk-container-latest-oci.tar
```

Host images then use it in one of two ways, without building Chromium:

* **embedded**: drop the `BBMULTICONFIG` line and set
  `KIOSK_CONTAINER_ARCHIVE_URI` (`file://` or remote, plus
  `KIOSK_CONTAINER_ARCHIVE_SHA256` for remote)
* **from a registry**: push it with
  `skopeo copy oci-archive:…-latest-oci.tar:latest docker://registry/chromium-kiosk:latest`,
  then set `KIOSK_EMBED_CONTAINER = "0"` and
  `KIOSK_IMAGE_SOURCE:pn-chromium-kiosk = "docker://registry/chromium-kiosk:latest"`.
  The device pulls the image on first boot, which needs network access.

If `chromium-kiosk-container-bundle` has no source (no multiconfig and no
URI), it is skipped with a message that says what to set.

The default model (Qwen2.5-0.5B-Instruct Q4_K_M, about 490 MB) is fetched from
Hugging Face and checked against a pinned SHA256. To change it:

* another remote model: set `KIOSK_LLM_MODEL_URI` and `KIOSK_LLM_MODEL_SHA256`
  (and `KIOSK_LLM_MODEL_LICENSE` / `_LICENSE_MD5` if the license differs)
* a local file: `KIOSK_LLM_MODEL_URI = "file:///path/to/model.gguf"`
* no LLM at all:
  ```
  KIOSK_LLM_ENABLE = "0"
  KIOSK_URL:pn-chromium-kiosk = "https://example.com/"
  ```

Without kas, add the layers above to `bblayers.conf`, use
`DISTRO = "qcom-distro"`, set `CONTAINER_PROFILE = "podman"` and
`BBMULTICONFIG += "kiosk-container"`, and run
`bitbake qcom-chromium-kiosk-image`. The container alone is
`bitbake mc:kiosk-container:chromium-kiosk-container`.

## Configuration

Build time (local.conf / kas):

| Variable | Default | |
|----------|---------|---|
| `KIOSK_URL` (recipe `chromium-kiosk`) | `http://127.0.0.1:8080/` | Page shown |
| `KIOSK_EMBED_CONTAINER` | `1` | Ship the container archive in the rootfs |
| `KIOSK_CONTAINER_ARCHIVE_URI` / `_SHA256` | empty | Prebuilt archive instead of the multiconfig |
| `KIOSK_IMAGE_SOURCE` (recipe `chromium-kiosk`) | `oci-archive:/usr/share/chromium-kiosk/chromium-kiosk-container.oci.tar:latest` | Where the device gets the image (any skopeo source) |
| `KIOSK_LLM_ENABLE` | `1` | Install llama-server + model |
| `KIOSK_LLM_MODEL_URI` / `_SHA256` / `_LICENSE` / `_LICENSE_MD5` | Qwen2.5-0.5B, Apache-2.0 | Model to ship |
| `KIOSK_CONTAINER_GPU_PACKAGES` | Mesa megadriver, gbm, EGL (+glvnd) | GL userspace in the container |
| `KIOSK_CONTAINER_FONTS`, `KIOSK_CONTAINER_EXTRA_INSTALL` | DejaVu | Extra container content |

Run time, on the target:

* `/etc/default/chromium-kiosk`: `KIOSK_URL`, `KIOSK_CHROMIUM_FLAGS`,
  `KIOSK_SANDBOX`, `KIOSK_PODMAN_ARGS` (for example extra `--device`s),
  `KIOSK_IMAGE_SOURCE` / `KIOSK_IMAGE_PULL` (where the image comes from;
  `KIOSK_IMAGE_PULL=always` checks the registry on every start)
* `/etc/default/kiosk-llm-server`: model path, port, extra `llama-server` args
* `/etc/chromium-kiosk/weston.ini`: compositor settings

Then `systemctl restart chromium-kiosk` (or `kiosk-llm-server`).
