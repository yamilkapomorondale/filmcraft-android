// Adaptaciones para Android. Se carga antes que la página original de FilmCraft y no la modifica.
(() => {
  "use strict";
  const native = window.FilmCraftAndroid;
  if (!native) return;

  // --- Abrir, guardar y exportar ------------------------------------------------------------
  // No depender de los selectores de File System Access, que varían según el WebView: sin ellos
  // la app usa <input type=file> (lo atiende MainActivity) y descargas (las atiende lo de abajo).
  // Hay que borrarlos: con "= undefined" la propiedad sigue existiendo y la app intenta usarla.
  delete window.showOpenFilePicker;
  delete window.showSaveFilePicker;

  const CHUNK = 768 * 1024;
  let queue = Promise.resolve();

  const base64 = (blob) => new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(reader.result.slice(reader.result.indexOf(",") + 1));
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(blob);
  });

  async function save(name, blob) {
    const id = native.begin(name);
    if (id < 0) return;
    try {
      for (let at = 0; at < blob.size; at += CHUNK) {
        if (!native.append(id, await base64(blob.slice(at, at + CHUNK)))) throw new Error("write failed");
      }
      if (!native.finish(id)) throw new Error("close failed");
    } catch (error) {
      native.abort(id);
      throw error;
    }
  }

  document.addEventListener("click", (event) => {
    const link = event.target;
    if (!(link instanceof HTMLAnchorElement) || !link.hasAttribute("download") || !link.href.startsWith("blob:")) return;
    event.preventDefault();
    const name = link.download || "filmcraft";
    const blob = fetch(link.href).then((r) => r.blob()); // ya mismo: la app revoca la URL después
    queue = queue.then(async () => save(name, await blob)).catch((error) => console.error("save failed", error));
  }, true);

  // --- Audio --------------------------------------------------------------------------------
  // Algunos WebView no cargan un worklet servido desde la app: reintentar desde un blob.
  if (window.AudioWorklet) {
    const addModule = AudioWorklet.prototype.addModule;
    AudioWorklet.prototype.addModule = function (url, options) {
      return addModule.call(this, url, options).catch(async () => {
        const code = await (await fetch(url)).text();
        const local = URL.createObjectURL(new Blob([code], { type: "text/javascript" }));
        return addModule.call(this, local, options);
      });
    };
  }

  // --- Escala inicial -----------------------------------------------------------------------
  // La interfaz es de escritorio. En el primer arranque en un teléfono se elige una escala que
  // deje unos 1200×560 puntos útiles. Se cambia en Settings ▸ Appearance ▸ UI Scale.
  const DONE = "filmcraft-android.scale";
  const timer = setInterval(async () => {
    const load = window.filmcraftLoad;
    if (load && (load.error || load.fatal)) clearInterval(timer);
    if (!load || !load.readyMs || !window.filmcraft) return;
    clearInterval(timer);
    if (localStorage.getItem(DONE)) return;
    const dpr = window.devicePixelRatio || 1;
    const long = Math.max(innerWidth, innerHeight) * dpr;
    const short = Math.min(innerWidth, innerHeight) * dpr;
    const fit = Math.min(long / 1200, short / 560);
    try {
      if (fit < dpr) {
        const percent = [200, 175, 150, 125].find((p) => p / 100 <= fit) || 100;
        await window.filmcraft.execute("prefs.set", { key: "appearance.uiScale", value: String(percent) });
      }
      localStorage.setItem(DONE, "1");
    } catch (error) {
      console.warn("could not set the initial UI scale", error);
    }
  }, 250);
})();
