@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package de.egril.defender.ui.mousepointer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import de.egril.defender.ui.isMobileWebBrowser
import de.egril.defender.ui.settings.AppSettings
import de.egril.defender.ui.settings.MousePointerSource
import defender_of_egril.composeapp.generated.resources.Res

@JsFun(
    """
    (source, direction, scale, brightness, imageUrl, textImageUrl, attackImageUrl, attackWidth) => {
        // The pointer is a native CSS cursor (cursor: url(...)), drawn by the browser, so it keeps
        // moving while the main thread is busy (e.g. while resources load). Compose's canvas lives
        // in a shadow root, so the cursor is set both on the canvas and on the document stylesheet.
        if (!window.__defenderPointerInit) {
            window.__defenderPointerInit = true;
            const style = document.createElement("style");
            style.id = "__defenderPointerStyle";
            document.head.appendChild(style);
            window.__defenderPointerActive = false;
            window.__defenderPointerVariants = null;
            window.__defenderRequestedCursor = "default";
            window.__defenderAppliedCursor = null;
            window.__defenderPointerLastClient = null;
            window.__defenderCursorFits = true;
            window.__defenderPointerObservedCanvases = [];

            // Picks the variant (normal hand/gauntlet, text I-beam, or attack crosshair) matching the
            // cursor Compose most recently requested on the canvas.
            const selectVariant = () => {
                const variants = window.__defenderPointerVariants;
                const requested = window.__defenderRequestedCursor;
                return (requested === "crosshair" && variants.attack) ? variants.attack :
                    (requested === "text" && variants.text) ? variants.text : variants.normal;
            };
            // Browsers silently fall back to the system arrow when the cursor image would be clipped
            // by the viewport edge, so near the edges the requested system cursor is used instead.
            const cursorFitsAt = (variant, x, y) =>
                x - variant.hotspot.x >= 0 && y - variant.hotspot.y >= 0 &&
                x - variant.hotspot.x + variant.width <= window.innerWidth &&
                y - variant.hotspot.y + variant.height <= window.innerHeight;

            const applyCursor = () => {
                if (!window.__defenderPointerActive) return;
                const requested = window.__defenderRequestedCursor;
                const variant = selectVariant();
                const last = window.__defenderPointerLastClient;
                const fits = !last || cursorFitsAt(variant, last.x, last.y);
                window.__defenderCursorFits = fits;
                const value = fits
                    ? "url(\"" + variant.src + "\") " + variant.hotspot.x + " " + variant.hotspot.y + ", " + requested
                    : requested;
                window.__defenderAppliedCursor = value;
                style.textContent = "*, *:hover { cursor: " + value + " !important; }";
                for (const canvas of window.__defenderPointerObservedCanvases) {
                    canvas.style.setProperty("cursor", value, "important");
                }
            };
            window.__defenderApplyCursor = applyCursor;

            document.addEventListener("mousemove", (event) => {
                window.__defenderPointerLastClient = { x: event.clientX, y: event.clientY };
                if (!window.__defenderPointerActive) return;
                if (cursorFitsAt(selectVariant(), event.clientX, event.clientY) !== window.__defenderCursorFits) {
                    applyCursor();
                }
            }, true);

            // Compose maps PointerIcon.Text (used for markable/selectable text, just like on
            // desktop) to a "text" CSS cursor set directly on the underlying canvas. Compose for
            // wasmJs may render that canvas inside a shadow DOM subtree (e.g. for dialogs/popups
            // such as the achievement notification or the villains preview), so a document-level
            // stylesheet rule cannot see or override it - each canvas has to be found and reacted
            // to individually via a MutationObserver on its "style" attribute.
            const captureAndHide = (canvas) => {
                const value = canvas.style.cursor;
                // Ignore our own writes (url(...) cursor or the applied fallback keyword).
                if (!value || value.startsWith("url(") || value === window.__defenderAppliedCursor) return;
                window.__defenderRequestedCursor = value;
                applyCursor();
            };
            const observeCanvas = (canvas) => {
                if (window.__defenderPointerObservedCanvases.indexOf(canvas) !== -1) return;
                window.__defenderPointerObservedCanvases.push(canvas);
                new MutationObserver(() => captureAndHide(canvas)).observe(canvas, {
                    attributes: true,
                    attributeFilter: ["style"],
                });
                captureAndHide(canvas);
            };
            // querySelectorAll does not pierce shadow DOM, and Compose's canvas lives in an open
            // shadow root, so roots are walked explicitly and watched for new canvases/roots.
            const watchedRoots = new WeakSet();
            const scanTree = (node) => {
                if (node.tagName === "CANVAS") {
                    observeCanvas(node);
                }
                if (node.shadowRoot) {
                    watchRoot(node.shadowRoot);
                }
                for (const child of node.children || []) {
                    scanTree(child);
                }
            };
            const onMutations = (records) => {
                for (const record of records) {
                    for (const node of record.addedNodes) {
                        scanTree(node);
                    }
                }
            };
            const watchRoot = (root) => {
                if (watchedRoots.has(root)) return;
                watchedRoots.add(root);
                new MutationObserver(onMutations).observe(root, { childList: true, subtree: true });
                scanTree(root);
            };
            watchRoot(document);
        }

        const style = document.getElementById("__defenderPointerStyle");

        const resetCursor = () => {
            if (window.__defenderPointerActive) {
                // Restore the cursor Compose last requested, which our writes replaced.
                const requested = window.__defenderRequestedCursor;
                for (const canvas of window.__defenderPointerObservedCanvases) {
                    canvas.style.cursor = requested;
                }
            }
            window.__defenderPointerActive = false;
            window.__defenderPointerVariants = null;
            window.__defenderAppliedCursor = null;
            style.textContent = "";
        };
        if (source === "SYSTEM" || !imageUrl) {
            resetCursor();
            return;
        }

        const revision = (window.__defenderPointerRevision || 0) + 1;
        window.__defenderPointerRevision = revision;

        const applyBrightness = (context, width, height, attack) => {
            if ((attack || source === "GAME") && brightness !== 0) {
                const imageData = context.getImageData(0, 0, width, height);
                const factor = 1 + brightness;
                for (let index = 0; index < imageData.data.length; index += 4) {
                    const red = imageData.data[index];
                    const green = imageData.data[index + 1];
                    const blue = imageData.data[index + 2];
                    if (!(red < 120 || green < 70 || blue < 50 || red < green || green < blue)) {
                        imageData.data[index] = Math.min(255, Math.round(red * factor));
                        imageData.data[index + 1] = Math.min(255, Math.round(green * factor));
                        imageData.data[index + 2] = Math.min(255, Math.round(blue * factor));
                    }
                }
                context.putImageData(imageData, 0, 0);
            } else if (source === "GAUNTLET" || attack) {
                const imageData = context.getImageData(0, 0, width, height);
                const factor = attack ? 1.18 : 1.3;
                for (let index = 0; index < imageData.data.length; index += 4) {
                    imageData.data[index] = Math.min(255, Math.round(imageData.data[index] * factor));
                    imageData.data[index + 1] = Math.min(255, Math.round(imageData.data[index + 1] * factor));
                    imageData.data[index + 2] = Math.min(255, Math.round(imageData.data[index + 2] * factor));
                }
                context.putImageData(imageData, 0, 0);
            }
        };

        // Halves the source repeatedly so the final resample is small; a single large downscale aliases.
        const halveUntilNear = (input, targetWidth) => {
            let current = input;
            while (current.width / 2 >= targetWidth) {
                const half = document.createElement("canvas");
                half.width = Math.round(current.width / 2);
                half.height = Math.round(current.height / 2);
                const halfContext = half.getContext("2d");
                halfContext.imageSmoothingEnabled = true;
                halfContext.imageSmoothingQuality = "high";
                halfContext.drawImage(current, 0, 0, half.width, half.height);
                current = half;
            }
            return current;
        };

        const buildVariant = (image, baseWidth, hotspotSourceX, hotspotSourceY, attack = false) =>
            new Promise((resolve) => {
                // Browsers ignore CSS cursor images wider than 128px.
                const cursorWidth = Math.min(128, attack
                    ? baseWidth
                    : Math.min(baseWidth, Math.max(16, Math.round(baseWidth * scale))));
                const cursorHeight = Math.max(16, Math.round(image.height * cursorWidth / image.width));
                const cursorCanvas = document.createElement("canvas");
                cursorCanvas.width = cursorWidth;
                cursorCanvas.height = cursorHeight;
                const context = cursorCanvas.getContext("2d");
                context.imageSmoothingEnabled = true;
                context.imageSmoothingQuality = "high";
                context.drawImage(halveUntilNear(image, cursorWidth), 0, 0, cursorWidth, cursorHeight);
                applyBrightness(context, cursorWidth, cursorHeight, attack);

                const hotspotX = Math.round(hotspotSourceX * cursorWidth / image.width);
                const hotspotY = Math.round(hotspotSourceY * cursorHeight / image.height);
                resolve({
                    src: cursorCanvas.toDataURL("image/png"),
                    width: cursorWidth,
                    height: cursorHeight,
                    hotspot: { x: hotspotX, y: hotspotY },
                });
            });

        const loadImage = (url) =>
            new Promise((resolve, reject) => {
                if (!url) {
                    resolve(null);
                    return;
                }
                const image = new Image();
                image.onload = () => resolve(image);
                image.onerror = () => resolve(null);
                image.src = url;
            });

        Promise.all([loadImage(imageUrl), loadImage(textImageUrl), loadImage(attackImageUrl)]).then(([normalImage, textImage, attackImage]) => {
            if (window.__defenderPointerRevision !== revision) return;
            if (!normalImage) {
                resetCursor();
                return;
            }

            const sourceHotspotX =
                source === "GAUNTLET"
                    ? (direction === "RIGHT" ? 307 : 772)
                    : (direction === "RIGHT" ? 306 : 771);

            Promise.all([
                buildVariant(normalImage, 160, sourceHotspotX, 140),
                textImage ? buildVariant(textImage, 64, 540, 294) : Promise.resolve(null),
                attackImage ? buildVariant(attackImage, attackWidth, 540, 540, true) : Promise.resolve(null),
            ]).then(([normalVariant, textVariant, attackVariant]) => {
                if (window.__defenderPointerRevision !== revision) return;
                window.__defenderPointerVariants = { normal: normalVariant, text: textVariant, attack: attackVariant };
                window.__defenderPointerActive = true;
                window.__defenderApplyCursor();
            });
        });
    }
    """,
)
private external fun applyWebMousePointer(
    source: String,
    direction: String,
    scale: Float,
    brightness: Float,
    imageUrl: String?,
    textImageUrl: String?,
    attackImageUrl: String?,
    attackWidth: Int,
)

private fun resourceFileNameFor(
    source: MousePointerSource,
    direction: String,
): String? =
    when (source) {
        MousePointerSource.SYSTEM -> null
        MousePointerSource.GAUNTLET ->
            if (direction == "RIGHT") "mouse_pointer_gauntlet_right.png" else "mouse_pointer_gauntlet_left.png"
        MousePointerSource.GAME ->
            if (direction == "RIGHT") "mouse_pointer_hand_right.png" else "mouse_pointer_hand_left.png"
    }

// Returns the resource URL directly instead of copying the PNG bytes into a Blob: copying
// ~1 MB byte-by-byte through JS interop blocked the main thread (the UI froze on start and
// world map pages), while the browser can load the image from the URL asynchronously.
private fun resourceUrlFor(fileName: String): String = Res.getUri("drawable/$fileName")

@Composable
actual fun PlatformMousePointerEffect() {
    val configuredSource by AppSettings.mousePointerSource
    val direction by AppSettings.mousePointerDirection
    val size by AppSettings.mousePointerSize
    val brightness by AppSettings.mousePointerSkinBrightness
    // Touch devices have no hover pointer, so the custom overlay would only hide the system cursor
    // and float over the page; always fall back to the system pointer on mobile browsers.
    val source = if (isMobileWebBrowser()) MousePointerSource.SYSTEM else configuredSource

    LaunchedEffect(source, direction, size, brightness) {
        val directionName = direction.name
        val fileName = resourceFileNameFor(source, directionName)
        val imageUrl = fileName?.let { resourceUrlFor(it) }
        val textImageUrl =
            if (source != MousePointerSource.SYSTEM) resourceUrlFor("mouse_pointer_text.png") else null
        val attackImageUrl =
            if (source != MousePointerSource.SYSTEM) resourceUrlFor("mouse_pointer_attack.png") else null
        applyWebMousePointer(
            source = source.name,
            direction = directionName,
            scale = size.scale,
            brightness = if (source == MousePointerSource.GAME) brightness else 0f,
            imageUrl = imageUrl,
            textImageUrl = textImageUrl,
            attackImageUrl = attackImageUrl,
            attackWidth = MANUAL_ATTACK_POINTER_WIDTH_PX,
        )
    }
}
