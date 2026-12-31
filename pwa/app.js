(() => {
  "use strict";

  const STORAGE_KEY = "fruit_and_smash_pwa_v1";
  const MAX_LEVELS = 12;

  /* ---------------- DEFAULT STATE & PERSISTENCE ---------------- */
  function defaultState() {
    return {
      settings: { sound: true, vibration: true },
      fruit_rush: { highestLevel: 1, highScore: 0, stars: {} },
      bottle_smash: { highestLevel: 1, highScore: 0, stars: {} },
      matchesCompleted: 0,
    };
  }

  function loadState() {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (!raw) return defaultState();
      const parsed = JSON.parse(raw);
      return {
        settings: {
          sound: parsed.settings?.sound !== false,
          vibration: parsed.settings?.vibration !== false,
        },
        fruit_rush: {
          highestLevel: Math.min(MAX_LEVELS, Math.max(1, Number(parsed.fruit_rush?.highestLevel) || 1)),
          highScore: Math.max(0, Number(parsed.fruit_rush?.highScore) || 0),
          stars: parsed.fruit_rush?.stars && typeof parsed.fruit_rush.stars === "object" ? parsed.fruit_rush.stars : {},
        },
        bottle_smash: {
          highestLevel: Math.min(MAX_LEVELS, Math.max(1, Number(parsed.bottle_smash?.highestLevel) || 1)),
          highScore: Math.max(0, Number(parsed.bottle_smash?.highScore) || 0),
          stars: parsed.bottle_smash?.stars && typeof parsed.bottle_smash.stars === "object" ? parsed.bottle_smash.stars : {},
        },
        matchesCompleted: Math.max(0, Number(parsed.matchesCompleted) || 0),
      };
    } catch {
      return defaultState();
    }
  }

  let appState = loadState();

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(appState));
    } catch {
      // Storage unavailable (private mode, etc.)
    }
  }

  /* ---------------- WEB AUDIO API SYNTHESIZER ---------------- */
  const SoundFX = {
    ctx: null,
    ensureContext() {
      if (!appState.settings.sound) return null;
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (!AudioCtx) return null;
      if (!this.ctx) this.ctx = new AudioCtx();
      if (this.ctx.state === "suspended") this.ctx.resume().catch(() => {});
      return this.ctx;
    },
    tone(startFreq, endFreq, duration, gainVal, type = "sine", delaySec = 0) {
      const ctx = this.ensureContext();
      if (!ctx) return;
      const now = ctx.currentTime + delaySec;
      const osc = ctx.createOscillator();
      const gain = ctx.createGain();
      osc.type = type;
      osc.frequency.setValueAtTime(startFreq, now);
      osc.frequency.exponentialRampToValueAtTime(Math.max(20, endFreq), now + duration);
      gain.gain.setValueAtTime(0.0001, now);
      gain.gain.exponentialRampToValueAtTime(gainVal, now + 0.015);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);
      osc.connect(gain);
      gain.connect(ctx.destination);
      osc.start(now);
      osc.stop(now + duration + 0.02);
    },
    noise(duration, gainVal, filterFreq = 1200, filterType = "bandpass", delaySec = 0) {
      const ctx = this.ensureContext();
      if (!ctx) return;
      const now = ctx.currentTime + delaySec;
      const bufferSize = Math.floor(ctx.sampleRate * duration);
      const buffer = ctx.createBuffer(1, bufferSize, ctx.sampleRate);
      const data = buffer.getChannelData(0);
      for (let i = 0; i < bufferSize; i++) data[i] = Math.random() * 2 - 1;
      const src = ctx.createBufferSource();
      src.buffer = buffer;
      const filter = ctx.createBiquadFilter();
      filter.type = filterType;
      filter.frequency.setValueAtTime(filterFreq, now);
      const gain = ctx.createGain();
      gain.gain.setValueAtTime(gainVal, now);
      gain.gain.exponentialRampToValueAtTime(0.0001, now + duration);
      src.connect(filter);
      filter.connect(gain);
      gain.connect(ctx.destination);
      src.start(now);
      src.stop(now + duration + 0.02);
    },
    tap() { this.tone(520, 760, 0.06, 0.14); },
    pop(combo = 0) {
      const boost = Math.min(8, combo) * 45;
      this.tone(520 + boost, 980 + boost, 0.11, 0.22);
      this.tone(1040 + boost, 1520 + boost, 0.09, 0.11, "sine", 0.03);
    },
    wrong() { this.tone(190, 120, 0.22, 0.18, "sawtooth"); },
    stretch() { this.tone(180, 260, 0.06, 0.08); },
    launch() {
      this.noise(0.16, 0.16, 700, "bandpass");
      this.tone(420, 160, 0.14, 0.12);
    },
    clink() {
      this.tone(1480, 1340, 0.09, 0.12);
      this.tone(2240, 2060, 0.07, 0.08);
    },
    shatter() {
      this.noise(0.28, 0.26, 2600, "highpass");
      [2150, 2870, 3420, 4120, 2600].forEach((f, idx) => {
        this.tone(f, f * 0.94, 0.12, 0.08, "triangle", idx * 0.024);
      });
    },
    explosion() {
      this.tone(135, 32, 0.45, 0.32);
      this.noise(0.46, 0.28, 220, "lowpass");
    },
    win() {
      [523.25, 659.25, 783.99, 1046.5].forEach((f, idx) => {
        this.tone(f, f * 1.01, idx === 3 ? 0.34 : 0.18, 0.18, "sine", idx * 0.105);
      });
    },
    lose() {
      [392, 349.23, 293.66].forEach((f, idx) => {
        this.tone(f, f * 0.94, 0.20, 0.12, "sawtooth", idx * 0.15);
      });
    },
  };

  /* ---------------- HAPTICS ---------------- */
  const Haptics = {
    pulse(pattern) {
      if (!appState.settings.vibration || !navigator.vibrate) return;
      try { navigator.vibrate(pattern); } catch {}
    },
    tap() { this.pulse(16); },
    pop() { this.pulse(26); },
    error() { this.pulse([50, 35, 65]); },
    shatter() { this.pulse(40); },
    explosion() { this.pulse([100, 40, 150]); },
    win() { this.pulse([45, 45, 45, 45, 90]); },
  };

  /* ---------------- BALANCED AD MANAGER HOOK ---------------- */
  const AdManager = {
    bannerVisible: true,
    interstitialTimer: null,
    rewardTimer: null,

    showInterstitialIfDue() {
      if (appState.matchesCompleted > 0 && appState.matchesCompleted % 5 === 0) {
        this.showInterstitial(appState.matchesCompleted);
      }
    },

    showInterstitial(count) {
      const modal = document.getElementById("modal-interstitial");
      const copy = document.getElementById("interstitial-copy");
      const bar = document.getElementById("interstitial-progress");
      const btn = document.getElementById("btn-close-interstitial");
      copy.textContent = `Shown every 5 completed matches (#${count}). Active gameplay is never interrupted.`;
      modal.classList.remove("hidden");
      let left = 3;
      btn.disabled = true;
      btn.textContent = `Close in ${left}s`;
      bar.style.width = "0%";
      clearInterval(this.interstitialTimer);
      requestAnimationFrame(() => { bar.style.width = "100%"; });
      bar.style.transition = "width 3s linear";

      this.interstitialTimer = setInterval(() => {
        left -= 1;
        if (left <= 0) {
          clearInterval(this.interstitialTimer);
          btn.disabled = false;
          btn.textContent = "Continue Playing";
        } else {
          btn.textContent = `Close in ${left}s`;
        }
      }, 1000);

      btn.onclick = () => {
        clearInterval(this.interstitialTimer);
        bar.style.transition = "none";
        modal.classList.add("hidden");
      };
    },

    showRewarded(rewardLabel, onReward) {
      const modal = document.getElementById("modal-rewarded");
      const copy = document.getElementById("rewarded-copy");
      const bar = document.getElementById("rewarded-progress");
      const btn = document.getElementById("btn-claim-reward");
      modal.classList.remove("hidden");
      let left = 3;
      btn.disabled = true;
      btn.textContent = "Watching...";
      copy.textContent = `Playing short preview... reward unlocks in ${left}s`;
      bar.style.transition = "none";
      bar.style.width = "0%";
      clearInterval(this.rewardTimer);
      requestAnimationFrame(() => {
        bar.style.transition = "width 3s linear";
        bar.style.width = "100%";
      });

      this.rewardTimer = setInterval(() => {
        left -= 1;
        if (left <= 0) {
          clearInterval(this.rewardTimer);
          copy.textContent = `Reward ready: ${rewardLabel}`;
          btn.disabled = false;
          btn.textContent = `Claim ${rewardLabel}`;
        } else {
          copy.textContent = `Playing short preview... reward unlocks in ${left}s`;
        }
      }, 1000);

      btn.onclick = () => {
        clearInterval(this.rewardTimer);
        modal.classList.add("hidden");
        if (typeof onReward === "function") onReward();
      };
    },
  };
  window.AdManager = AdManager;

  /* ---------------- FRUIT SVG ARTWORK ---------------- */
  const FRUIT_NAMES = {
    banana: "BANANA",
    apple: "APPLE",
    mango: "MANGO",
    grapes: "GRAPES",
    strawberry: "STRAWBERRY",
    orange: "ORANGE",
    watermelon: "MELON",
    bomb: "BOMB",
    rotten: "ROTTEN",
  };

  const REGULAR_FRUITS = ["banana", "apple", "mango", "grapes", "strawberry", "orange", "watermelon"];

  function fruitSvg(kind) {
    switch (kind) {
      case "banana":
        return `<svg viewBox="0 0 100 100"><defs><linearGradient id="bnG" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#FFF36D"/><stop offset="55%" stop-color="#FFD000"/><stop offset="100%" stop-color="#E5A400"/></linearGradient></defs><path d="M22 72 C42 90, 80 70, 82 20 C72 17, 67 23, 65 30 C58 56, 38 64, 22 62 Z" fill="url(#bnG)" stroke="#C58A00" stroke-width="2.5" stroke-linejoin="round"/><path d="M34 68 Q62 63 72 35" fill="none" stroke="rgba(255,255,255,0.7)" stroke-width="4.5" stroke-linecap="round"/><circle cx="21" cy="67" r="4.5" fill="#6B4423"/><rect x="73" y="12" width="9" height="10" rx="3" fill="#6B4423"/></svg>`;
      case "apple":
        return `<svg viewBox="0 0 100 100"><defs><radialGradient id="apG" cx="38%" cy="40%" r="60%"><stop offset="0%" stop-color="#FF5C6C"/><stop offset="55%" stop-color="#E01E37"/><stop offset="100%" stop-color="#9E0B22"/></radialGradient></defs><path d="M50 30 C36 16, 12 28, 16 58 C20 84, 40 90, 50 83 C60 90, 80 84, 84 58 C88 28, 64 16, 50 30 Z" fill="url(#apG)"/><path d="M50 30 L54 12" stroke="#6B4423" stroke-width="5.5" stroke-linecap="round"/><path d="M52 22 Q72 8 78 22 Q66 30 52 22 Z" fill="#2DC653"/><ellipse cx="32" cy="46" rx="6.5" ry="11" fill="rgba(255,255,255,0.55)" transform="rotate(-14 32 46)"/></svg>`;
      case "rotten":
        return `<svg viewBox="0 0 100 100"><path d="M50 30 C36 16, 12 28, 16 58 C20 84, 40 90, 50 83 C60 90, 80 84, 84 58 C88 28, 64 16, 50 30 Z" fill="#6B705C" stroke="#3E4027" stroke-width="2"/><path d="M50 30 L54 12" stroke="#4F3B22" stroke-width="5.5" stroke-linecap="round"/><path d="M52 22 Q72 8 78 22 Q66 30 52 22 Z" fill="#535D3C"/><circle cx="36" cy="56" r="10" fill="rgba(40,34,20,0.65)"/><circle cx="65" cy="66" r="8" fill="rgba(40,34,20,0.6)"/><path d="M40 40 L60 60 M60 40 L40 60" stroke="#251F14" stroke-width="6" stroke-linecap="round"/></svg>`;
      case "mango":
        return `<svg viewBox="0 0 100 100"><defs><linearGradient id="mgG" x1="0" y1="0" x2="1" y2="1"><stop offset="0%" stop-color="#FFD166"/><stop offset="55%" stop-color="#FF9F1C"/><stop offset="100%" stop-color="#E73C51"/></linearGradient></defs><g transform="rotate(-22 50 55)"><path d="M50 18 C86 24, 88 78, 48 88 C22 82, 16 38, 50 18 Z" fill="url(#mgG)"/><ellipse cx="36" cy="44" rx="6" ry="12" fill="rgba(255,255,255,0.46)"/></g><path d="M46 20 Q68 5 80 22 Q62 28 46 20 Z" fill="#1EB980"/><path d="M46 22 L42 11" stroke="#6B4423" stroke-width="5" stroke-linecap="round"/></svg>`;
      case "grapes":
        return `<svg viewBox="0 0 100 100"><path d="M50 12 L50 28" stroke="#5A8F29" stroke-width="5.5" stroke-linecap="round"/><path d="M50 20 Q72 6 76 24 Q60 28 50 20 Z" fill="#38B000"/><g fill="#7B2CBF" stroke="#480CA8" stroke-width="2"><circle cx="34" cy="38" r="14"/><circle cx="50" cy="36" r="14"/><circle cx="66" cy="38" r="14"/><circle cx="41" cy="56" r="14"/><circle cx="59" cy="56" r="14"/><circle cx="50" cy="74" r="14"/></g><g fill="rgba(255,255,255,0.52)"><circle cx="29" cy="33" r="4"/><circle cx="45" cy="31" r="4"/><circle cx="61" cy="33" r="4"/><circle cx="36" cy="51" r="4"/><circle cx="54" cy="51" r="4"/><circle cx="45" cy="69" r="4"/></g></svg>`;
      case "strawberry":
        return `<svg viewBox="0 0 100 100"><defs><radialGradient id="sbG" cx="38%" cy="42%" r="60%"><stop offset="0%" stop-color="#FF5E88"/><stop offset="60%" stop-color="#FF1E56"/><stop offset="100%" stop-color="#C9003B"/></radialGradient></defs><path d="M50 88 C16 72, 12 30, 34 26 Q50 22 66 26 C88 30, 84 72, 50 88 Z" fill="url(#sbG)"/><path d="M28 26 L38 14 L50 24 L62 14 L72 26 Q50 36 28 26 Z" fill="#2DC653"/><g fill="#FFE66D"><ellipse cx="34" cy="45" rx="2.5" ry="3.8"/><ellipse cx="50" cy="42" rx="2.5" ry="3.8"/><ellipse cx="66" cy="45" rx="2.5" ry="3.8"/><ellipse cx="41" cy="59" rx="2.5" ry="3.8"/><ellipse cx="59" cy="59" rx="2.5" ry="3.8"/><ellipse cx="50" cy="72" rx="2.5" ry="3.8"/></g><ellipse cx="31" cy="42" rx="4.5" ry="9" fill="rgba(255,255,255,0.42)" transform="rotate(-12 31 42)"/></svg>`;
      case "orange":
        return `<svg viewBox="0 0 100 100"><defs><radialGradient id="orG" cx="35%" cy="38%" r="65%"><stop offset="0%" stop-color="#FFCA3A"/><stop offset="55%" stop-color="#FF7F11"/><stop offset="100%" stop-color="#D64B00"/></radialGradient></defs><circle cx="50" cy="56" r="35" fill="url(#orG)"/><path d="M50 21 L52 11" stroke="#6B4423" stroke-width="5.5" stroke-linecap="round"/><path d="M50 21 Q72 7 78 25 Q62 30 50 21 Z" fill="#2DC653"/><ellipse cx="34" cy="40" rx="8" ry="5.5" fill="rgba(255,255,255,0.5)" transform="rotate(-24 34 40)"/></svg>`;
      case "watermelon":
        return `<svg viewBox="0 0 100 100"><path d="M12 46 A38 38 0 0 0 88 46 Z" fill="#25A244"/><path d="M18 46 A32 32 0 0 0 82 46 Z" fill="#E9F5DB"/><path d="M23 46 A27 27 0 0 0 77 46 Z" fill="#FF4D6D"/><g fill="#1F2421"><circle cx="38" cy="55" r="3.2"/><circle cx="50" cy="59" r="3.2"/><circle cx="62" cy="55" r="3.2"/><circle cx="44" cy="65" r="3"/><circle cx="56" cy="65" r="3"/></g></svg>`;
      case "bomb":
        return `<svg viewBox="0 0 100 100"><rect x="40" y="20" width="20" height="12" rx="3" fill="#495057"/><path d="M50 22 Q56 8 72 16" fill="none" stroke="#9C6644" stroke-width="5" stroke-linecap="round"/><circle cx="74" cy="16" r="9" fill="#FFB703"/><circle cx="74" cy="16" r="5" fill="#FF4D00"/><circle cx="74" cy="16" r="2.5" fill="#FFFFCC"/><circle cx="50" cy="58" r="32" fill="#2B2D42"/><ellipse cx="36" cy="44" rx="7" ry="5.5" fill="rgba(255,255,255,0.38)" transform="rotate(-25 36 44)"/><circle cx="50" cy="58" r="8" fill="none" stroke="#EF233C" stroke-width="3.5"/></svg>`;
      default:
        return "";
    }
  }

  /* ---------------- NAVIGATION & UI HELPERS ---------------- */
  let currentGame = "fruit_rush";
  let selectedDiff = "medium";
  let activeScreen = "home";

  function showScreen(name) {
    activeScreen = name;
    document.querySelectorAll(".screen").forEach((s) => s.classList.remove("active"));
    document.getElementById(`screen-${name}`).classList.add("active");
    if (name !== "fruit-rush") stopFruitRush();
    if (name !== "bottle-smash") stopBottleSmash();
    if (name === "home") refreshHomeStats();
    if (name === "modes") refreshModeScreen();
  }

  function refreshHomeStats() {
    const f = appState.fruit_rush;
    const b = appState.bottle_smash;
    document.getElementById("home-fruit-level").textContent = `Lv ${f.highestLevel}`;
    const fs = document.getElementById("home-fruit-score");
    if (f.highScore > 0) {
      fs.textContent = String(f.highScore);
      fs.classList.remove("hidden");
    } else {
      fs.classList.add("hidden");
    }
    document.getElementById("home-bottle-level").textContent = `Lv ${b.highestLevel}`;
    const bs = document.getElementById("home-bottle-score");
    if (b.highScore > 0) {
      bs.textContent = String(b.highScore);
      bs.classList.remove("hidden");
    } else {
      bs.classList.add("hidden");
    }
  }

  function refreshModeScreen() {
    const isFruit = currentGame === "fruit_rush";
    const prog = appState[currentGame];
    document.getElementById("mode-game-title").textContent = isFruit ? "Fruit Rush" : "Bottle Smash";
    document.getElementById("mode-high-score").textContent = String(prog.highScore);
    document.getElementById("mode-banner-img").src = isFruit ? "./fruit-rush-banner.jpg" : "./bottle-smash-banner.jpg";
    document.getElementById("mode-1v1-sub").textContent = isFruit
      ? "P1 bottom, P2 top rotated 180° — simultaneous race!"
      : "Face-to-face turns rotated 180° with live score bar!";
    const diffLabel = selectedDiff.charAt(0).toUpperCase() + selectedDiff.slice(1);
    document.getElementById("mode-ai-sub").textContent = `Selected: ${diffLabel} AI — tap to change`;
    document.getElementById("btn-start-bot").textContent = `Start vs ${diffLabel} Bot`;
    document.getElementById("mode-solo-sub").textContent = `Unlocked Level ${prog.highestLevel} of ${MAX_LEVELS}`;

    const grid = document.getElementById("solo-level-grid");
    grid.innerHTML = "";
    for (let lvl = 1; lvl <= MAX_LEVELS; lvl++) {
      const unlocked = lvl <= prog.highestLevel;
      const stars = Number(prog.stars[lvl] || 0);
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "level-tile" + (lvl === prog.highestLevel ? " current" : "") + (!unlocked ? " locked" : "");
      if (unlocked) {
        const starHtml = [0, 1, 2].map((i) => `<span class="${i < stars ? "on" : ""}">&#9733;</span>`).join("");
        btn.innerHTML = `<span>${lvl}</span><span class="tile-stars">${starHtml}</span>`;
        btn.onclick = () => {
          SoundFX.tap();
          Haptics.tap();
          launchGame(currentGame, "solo", selectedDiff, lvl);
        };
      } else {
        btn.disabled = true;
        btn.innerHTML = `<span aria-label="Locked">&#128274;</span>`;
      }
      grid.appendChild(btn);
    }
  }

  function recordMatchFinished(gameId, mode, level, won, score, stars) {
    appState.matchesCompleted += 1;
    const prog = appState[gameId];
    if (score > prog.highScore) prog.highScore = score;
    if (mode === "solo" && won) {
      prog.highestLevel = Math.min(MAX_LEVELS, Math.max(prog.highestLevel, level + 1));
      const prev = Number(prog.stars[level] || 0);
      prog.stars[level] = Math.max(prev, Math.min(3, Math.max(1, stars)));
    }
    saveState();
    AdManager.showInterstitialIfDue();
  }

  function showResultModal({ headline, isWin, score, stars = 0, showNext = false, rewardLabel = null, onNext, onReward, onRetry, onExit }) {
    const modal = document.getElementById("modal-result");
    const h = document.getElementById("result-headline");
    h.textContent = headline;
    h.className = "result-headline " + (isWin ? "win" : "lose");

    const starsEl = document.getElementById("result-stars");
    if (stars > 0) {
      starsEl.innerHTML = [0, 1, 2].map((i) => `<span class="${i < stars ? "on" : ""}">&#9733;</span>`).join("");
      starsEl.classList.remove("hidden");
    } else {
      starsEl.classList.add("hidden");
    }

    const scoreEl = document.getElementById("result-score");
    if (score > 0) {
      scoreEl.textContent = `Score: ${score}`;
      scoreEl.classList.remove("hidden");
    } else {
      scoreEl.classList.add("hidden");
    }

    const btnNext = document.getElementById("btn-result-next");
    const btnReward = document.getElementById("btn-result-reward");
    const btnRetry = document.getElementById("btn-result-retry");
    const btnExit = document.getElementById("btn-result-exit");

    btnNext.classList.toggle("hidden", !showNext);
    btnNext.onclick = () => { modal.classList.add("hidden"); SoundFX.tap(); onNext?.(); };

    btnReward.classList.toggle("hidden", !rewardLabel);
    if (rewardLabel) {
      btnReward.textContent = `Watch Video (${rewardLabel})`;
      btnReward.onclick = () => {
        modal.classList.add("hidden");
        AdManager.showRewarded(rewardLabel, () => onReward?.());
      };
    }

    btnRetry.onclick = () => { modal.classList.add("hidden"); SoundFX.tap(); onRetry?.(); };
    btnExit.onclick = () => { modal.classList.add("hidden"); SoundFX.tap(); onExit?.(); };

    modal.classList.remove("hidden");
  }

  function triggerShakeEl(el) {
    el.classList.remove("shake-anim");
    void el.offsetWidth;
    el.classList.add("shake-anim");
  }

  /* ---------------- GAME 1: FRUIT RUSH ---------------- */
  const rushState = {
    mode: "solo",
    difficulty: "medium",
    level: 1,
    wave: 1,
    totalWaves: 1,
    hearts: 3,
    score: 0,
    combo: 0,
    timeLeft: 20,
    maxTime: 20,
    playing: false,
    rewardUsed: false,
    rafId: null,
    lastTs: 0,
    botTimer: null,
    confetti: [],
    p1: { target: "banana", tiles: [], stunUntil: 0 },
    p2: { target: "banana", tiles: [], stunUntil: 0 },
  };

  function soloRushConfig(level) {
    const table = [
      null,
      { rows: 3, cols: 3, targets: 3, time: 22, bombs: 0, rotten: 0, distinct: 3, multiWave: false },
      { rows: 3, cols: 3, targets: 4, time: 19, bombs: 1, rotten: 0, distinct: 4, multiWave: false },
      { rows: 4, cols: 3, targets: 4, time: 18, bombs: 1, rotten: 1, distinct: 4, multiWave: false },
      { rows: 4, cols: 3, targets: 5, time: 17, bombs: 2, rotten: 1, distinct: 5, multiWave: false },
      { rows: 4, cols: 4, targets: 5, time: 18, bombs: 2, rotten: 1, distinct: 5, multiWave: true },
      { rows: 4, cols: 4, targets: 6, time: 17, bombs: 2, rotten: 2, distinct: 6, multiWave: true },
      { rows: 4, cols: 4, targets: 6, time: 15, bombs: 3, rotten: 2, distinct: 6, multiWave: true },
      { rows: 5, cols: 4, targets: 7, time: 16, bombs: 3, rotten: 2, distinct: 7, multiWave: true },
      { rows: 5, cols: 4, targets: 7, time: 14, bombs: 3, rotten: 3, distinct: 7, multiWave: true },
      { rows: 5, cols: 4, targets: 8, time: 13, bombs: 4, rotten: 2, distinct: 7, multiWave: true },
      { rows: 5, cols: 4, targets: 8, time: 12, bombs: 4, rotten: 3, distinct: 7, multiWave: true },
      { rows: 5, cols: 4, targets: 9, time: 11, bombs: 5, rotten: 3, distinct: 7, multiWave: true },
    ];
    return table[Math.min(MAX_LEVELS, Math.max(1, level))];
  }

  function shuffle(arr) {
    for (let i = arr.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [arr[i], arr[j]] = [arr[j], arr[i]];
    }
    return arr;
  }

  function buildBoard(rows, cols, targetCount, bombs, rotten, distinct, forcedTarget = null) {
    const total = rows * cols;
    const pool = shuffle([...REGULAR_FRUITS]).slice(0, Math.min(REGULAR_FRUITS.length, Math.max(3, distinct)));
    const target = forcedTarget || pool[0];
    const others = pool.filter((f) => f !== target);
    const list = [];
    for (let i = 0; i < Math.min(targetCount, total - bombs - rotten); i++) list.push(target);
    for (let i = 0; i < bombs && list.length < total; i++) list.push("bomb");
    for (let i = 0; i < rotten && list.length < total; i++) list.push("rotten");
    while (list.length < total) list.push(others[Math.floor(Math.random() * others.length)]);
    shuffle(list);
    return {
      target,
      tiles: list.map((kind, idx) => ({ id: idx + 1, kind, picked: false })),
    };
  }

  function stopFruitRush() {
    rushState.playing = false;
    cancelAnimationFrame(rushState.rafId);
    clearTimeout(rushState.botTimer);
    rushState.confetti = [];
  }

  function spawnConfetti() {
    const canvas = document.getElementById("rush-confetti-canvas");
    const w = canvas.width = canvas.clientWidth || window.innerWidth;
    const h = canvas.height = canvas.clientHeight || window.innerHeight;
    const palette = ["#FF5A36", "#FFB703", "#00C48C", "#0095FF", "#8338EC", "#FF2A6D"];
    rushState.confetti = Array.from({ length: 48 }, (_, i) => {
      const angle = Math.random() * Math.PI * 2;
      const speed = 130 + Math.random() * 340;
      return {
        x: w / 2,
        y: h * 0.45,
        vx: Math.cos(angle) * speed,
        vy: Math.sin(angle) * speed - 180,
        r: 5 + Math.random() * 6,
        color: palette[i % palette.length],
        life: 1,
      };
    });
  }

  function startFruitRush(mode, difficulty, level) {
    stopFruitRush();
    rushState.mode = mode;
    rushState.difficulty = difficulty;
    rushState.level = level;
    rushState.wave = 1;
    rushState.score = 0;
    rushState.combo = 0;
    rushState.hearts = 3;
    rushState.rewardUsed = false;
    rushState.playing = true;
    rushState.p1.stunUntil = 0;
    rushState.p2.stunUntil = 0;

    const soloWrap = document.getElementById("rush-solo-wrap");
    const duelWrap = document.getElementById("rush-duel-wrap");

    if (mode === "solo") {
      soloWrap.classList.remove("hidden");
      duelWrap.classList.add("hidden");
      const cfg = soloRushConfig(level);
      rushState.totalWaves = cfg.multiWave ? 2 : 1;
      rushState.maxTime = cfg.time;
      rushState.timeLeft = cfg.time;
      loadRushWave();
    } else {
      soloWrap.classList.add("hidden");
      duelWrap.classList.remove("hidden");
      const p2Panel = document.getElementById("rush-p2-panel");
      p2Panel.classList.toggle("rotated", mode === "1v1");
      document.getElementById("rush-p2-label").textContent =
        mode === "1v1" ? "PLAYER 2" : `${difficulty.toUpperCase()} BOT`;
      const b1 = buildBoard(3, 4, 5, 0, 0, 5);
      const b2 = buildBoard(3, 4, 5, 0, 0, 5, b1.target);
      rushState.p1 = { target: b1.target, tiles: b1.tiles, stunUntil: 0 };
      rushState.p2 = { target: b2.target, tiles: b2.tiles, stunUntil: 0 };
      renderDuelBoards();
      if (mode === "bot") scheduleRushBotTap();
    }

    rushState.lastTs = performance.now();
    rushState.rafId = requestAnimationFrame(tickFruitRush);
  }

  function loadRushWave() {
    const cfg = soloRushConfig(rushState.level);
    const b = buildBoard(cfg.rows, cfg.cols, cfg.targets, cfg.bombs, cfg.rotten, cfg.distinct);
    rushState.p1 = { target: b.target, tiles: b.tiles, stunUntil: 0 };
    renderSoloRush();
  }

  function renderSoloRush() {
    const cfg = soloRushConfig(rushState.level);
    document.getElementById("rush-level-label").textContent =
      `Level ${rushState.level}` + (rushState.totalWaves > 1 ? ` • Wave ${rushState.wave}/${rushState.totalWaves}` : "");
    document.getElementById("rush-solo-score").textContent = String(rushState.score);
    document.getElementById("rush-hearts").innerHTML = [0, 1, 2]
      .map((i) => `<span class="${i < rushState.hearts ? "" : "heart-off"}">&#10084;&#65039;</span>`)
      .join("");

    const left = rushState.p1.tiles.filter((t) => t.kind === rushState.p1.target && !t.picked).length;
    const stunned = Date.now() < rushState.p1.stunUntil;
    const callout = document.getElementById("rush-callout");
    callout.classList.toggle("stunned", stunned);
    document.getElementById("rush-callout-label").textContent = stunned ? "STUNNED!" : "PICK ONLY";
    document.getElementById("rush-callout-icon").innerHTML = fruitSvg(rushState.p1.target);
    document.getElementById("rush-callout-name").textContent = FRUIT_NAMES[rushState.p1.target];
    document.getElementById("rush-callout-left").textContent = `${left} left`;

    const grid = document.getElementById("rush-solo-grid");
    grid.style.gridTemplateColumns = `repeat(${cfg.cols}, 1fr)`;
    grid.innerHTML = "";
    rushState.p1.tiles.forEach((tile) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "fruit-tile" + (tile.picked ? " picked" : "") + (tile.kind === "bomb" || tile.kind === "rotten" ? " hazard" : "");
      btn.innerHTML = fruitSvg(tile.kind);
      btn.setAttribute("aria-label", FRUIT_NAMES[tile.kind]);
      btn.addEventListener("pointerdown", (e) => {
        e.preventDefault();
        handleRushTap(true, tile.id, btn);
      });
      grid.appendChild(btn);
    });
  }

  function renderDuelBoards() {
    renderSingleDuelBoard(true, "rush-p1-grid", "rush-p1-panel", "rush-p1-icon", "rush-p1-left", "rush-p1-status", true);
    renderSingleDuelBoard(false, "rush-p2-grid", "rush-p2-panel", "rush-p2-icon", "rush-p2-left", "rush-p2-status", rushState.mode === "1v1");
  }

  function renderSingleDuelBoard(isP1, gridId, panelId, iconId, leftId, statusId, interactive) {
    const side = isP1 ? rushState.p1 : rushState.p2;
    const left = side.tiles.filter((t) => t.kind === side.target && !t.picked).length;
    const stunned = Date.now() < side.stunUntil;
    document.getElementById(panelId).classList.toggle("stunned", stunned);
    document.getElementById(iconId).innerHTML = fruitSvg(side.target);
    document.getElementById(leftId).textContent = `${left}/5`;
    document.getElementById(statusId).textContent = stunned ? "STUN!" : "PICK";

    const grid = document.getElementById(gridId);
    grid.innerHTML = "";
    side.tiles.forEach((tile) => {
      const btn = document.createElement("button");
      btn.type = "button";
      btn.className = "fruit-tile" + (tile.picked ? " picked" : "");
      btn.innerHTML = fruitSvg(tile.kind);
      btn.disabled = !interactive || tile.picked;
      btn.addEventListener("pointerdown", (e) => {
        e.preventDefault();
        if (!interactive) return;
        handleRushTap(isP1, tile.id, btn);
      });
      grid.appendChild(btn);
    });
  }

  function showPopup(text) {
    const z = document.getElementById("rush-popup-zone");
    z.innerHTML = `<span class="popup-burst">${text}</span>`;
  }

  function handleRushTap(isP1, tileId, btnEl) {
    if (!rushState.playing) return;
    const now = Date.now();
    const side = isP1 ? rushState.p1 : rushState.p2;
    if (now < side.stunUntil) return;
    const tile = side.tiles.find((t) => t.id === tileId);
    if (!tile || tile.picked) return;

    if (tile.kind === side.target) {
      tile.picked = true;
      if (btnEl) btnEl.classList.add("picked");
      SoundFX.pop(isP1 ? rushState.combo : 0);
      Haptics.pop();

      if (isP1) {
        rushState.combo += 1;
        const pts = 100 + (rushState.combo - 1) * 20;
        rushState.score += pts;
        if (rushState.mode === "solo") {
          document.getElementById("rush-solo-score").textContent = String(rushState.score);
          showPopup(rushState.combo >= 2 ? `+${pts} x${rushState.combo}` : "+1");
        }
      }

      const left = side.tiles.filter((t) => t.kind === side.target && !t.picked).length;
      if (rushState.mode === "solo") {
        document.getElementById("rush-callout-left").textContent = `${left} left`;
      } else {
        document.getElementById(isP1 ? "rush-p1-left" : "rush-p2-left").textContent = `${left}/5`;
      }

      if (left === 0) {
        if (rushState.mode === "solo") {
          if (rushState.wave < rushState.totalWaves) {
            rushState.wave += 1;
            SoundFX.win();
            loadRushWave();
          } else {
            rushState.playing = false;
            const bonus = Math.round(rushState.timeLeft * 50);
            rushState.score += bonus;
            const stars = rushState.hearts === 3 && rushState.timeLeft / rushState.maxTime >= 0.35 ? 3 : rushState.hearts >= 2 ? 2 : 1;
            SoundFX.win();
            Haptics.win();
            spawnConfetti();
            recordMatchFinished("fruit_rush", "solo", rushState.level, true, rushState.score, stars);
            showResultModal({
              headline: `Level ${rushState.level} Cleared!`,
              isWin: true,
              score: rushState.score,
              stars,
              showNext: rushState.level < MAX_LEVELS,
              onNext: () => startFruitRush("solo", rushState.difficulty, rushState.level + 1),
              onRetry: () => startFruitRush("solo", rushState.difficulty, rushState.level),
              onExit: () => showScreen("modes"),
            });
          }
        } else {
          rushState.playing = false;
          clearTimeout(rushState.botTimer);
          const p1Won = isP1;
          SoundFX.win();
          Haptics.win();
          spawnConfetti();
          recordMatchFinished("fruit_rush", rushState.mode, 1, p1Won, rushState.score, 0);
          showResultModal({
            headline: p1Won
              ? (rushState.mode === "1v1" ? "Player 1 Wins!" : "You Beat the Bot!")
              : (rushState.mode === "1v1" ? "Player 2 Wins!" : `${rushState.difficulty.toUpperCase()} Bot Wins!`),
            isWin: p1Won,
            score: rushState.score,
            onRetry: () => startFruitRush(rushState.mode, rushState.difficulty, 1),
            onExit: () => showScreen("modes"),
          });
        }
      }
    } else if (rushState.mode === "solo" && (tile.kind === "bomb" || tile.kind === "rotten")) {
      tile.picked = true;
      rushState.combo = 0;
      rushState.hearts = Math.max(0, rushState.hearts - 1);
      SoundFX.explosion();
      Haptics.explosion();
      triggerShakeEl(document.getElementById("screen-fruit-rush"));
      renderSoloRush();
      if (rushState.hearts === 0) {
        rushState.playing = false;
        SoundFX.lose();
        recordMatchFinished("fruit_rush", "solo", rushState.level, false, rushState.score, 0);
        showResultModal({
          headline: "Boom! Out of Hearts",
          isWin: false,
          score: rushState.score,
          rewardLabel: !rushState.rewardUsed ? "+1 Heart & +8s" : null,
          onReward: () => {
            rushState.rewardUsed = true;
            rushState.hearts = 1;
            rushState.timeLeft = Math.max(rushState.timeLeft, 8);
            rushState.playing = true;
            renderSoloRush();
            rushState.lastTs = performance.now();
            rushState.rafId = requestAnimationFrame(tickFruitRush);
          },
          onRetry: () => startFruitRush("solo", rushState.difficulty, rushState.level),
          onExit: () => showScreen("modes"),
        });
      }
    } else {
      SoundFX.wrong();
      Haptics.error();
      side.stunUntil = now + 750;
      if (isP1) rushState.combo = 0;
      if (btnEl) {
        btnEl.classList.add("wrong-flash");
        setTimeout(() => btnEl.classList.remove("wrong-flash"), 320);
      }
      triggerShakeEl(document.getElementById("screen-fruit-rush"));
      if (rushState.mode === "solo") {
        document.getElementById("rush-callout").classList.add("stunned");
        document.getElementById("rush-callout-label").textContent = "STUNNED!";
        setTimeout(() => {
          if (Date.now() >= rushState.p1.stunUntil && rushState.playing) {
            document.getElementById("rush-callout").classList.remove("stunned");
            document.getElementById("rush-callout-label").textContent = "PICK ONLY";
          }
        }, 780);
      } else {
        const panel = document.getElementById(isP1 ? "rush-p1-panel" : "rush-p2-panel");
        const st = document.getElementById(isP1 ? "rush-p1-status" : "rush-p2-status");
        panel.classList.add("stunned");
        st.textContent = "STUN!";
        setTimeout(() => {
          if (Date.now() >= side.stunUntil && rushState.playing) {
            panel.classList.remove("stunned");
            st.textContent = "PICK";
          }
        }, 780);
      }
    }
  }

  function scheduleRushBotTap() {
    clearTimeout(rushState.botTimer);
    if (!rushState.playing || rushState.mode !== "bot") return;
    const ranges = { easy: [1150, 1650], medium: [700, 1050], hard: [420, 660] };
    const mistakes = { easy: 0.18, medium: 0.08, hard: 0.02 };
    const [minMs, maxMs] = ranges[rushState.difficulty];
    const delay = minMs + Math.random() * (maxMs - minMs);
    rushState.botTimer = setTimeout(() => {
      if (!rushState.playing || rushState.mode !== "bot") return;
      if (Date.now() < rushState.p2.stunUntil) {
        scheduleRushBotTap();
        return;
      }
      const targets = rushState.p2.tiles.filter((t) => t.kind === rushState.p2.target && !t.picked);
      const wrongs = rushState.p2.tiles.filter((t) => t.kind !== rushState.p2.target && !t.picked);
      const pickWrong = Math.random() < mistakes[rushState.difficulty] && wrongs.length > 0;
      const chosen = pickWrong ? wrongs[Math.floor(Math.random() * wrongs.length)] : targets[Math.floor(Math.random() * targets.length)];
      if (chosen) {
        const grid = document.getElementById("rush-p2-grid");
        const idx = rushState.p2.tiles.indexOf(chosen);
        handleRushTap(false, chosen.id, grid.children[idx]);
      }
      scheduleRushBotTap();
    }, delay);
  }

  function tickFruitRush(ts) {
    const dt = Math.min(0.05, Math.max(0.001, (ts - rushState.lastTs) / 1000));
    rushState.lastTs = ts;

    if (rushState.mode === "solo" && rushState.playing) {
      rushState.timeLeft = Math.max(0, rushState.timeLeft - dt);
      const pct = Math.max(0, Math.min(100, (rushState.timeLeft / rushState.maxTime) * 100));
      const fill = document.getElementById("rush-timer-fill");
      fill.style.width = `${pct}%`;
      fill.classList.toggle("progress-fill--danger", rushState.timeLeft < 5);
      document.getElementById("rush-timer-text").textContent = `${Math.ceil(rushState.timeLeft)}s`;

      if (rushState.timeLeft <= 0) {
        rushState.playing = false;
        SoundFX.lose();
        Haptics.error();
        recordMatchFinished("fruit_rush", "solo", rushState.level, false, rushState.score, 0);
        showResultModal({
          headline: "Time's Up!",
          isWin: false,
          score: rushState.score,
          rewardLabel: !rushState.rewardUsed ? "+8s Time" : null,
          onReward: () => {
            rushState.rewardUsed = true;
            rushState.timeLeft = 8;
            rushState.playing = true;
            rushState.lastTs = performance.now();
            rushState.rafId = requestAnimationFrame(tickFruitRush);
          },
          onRetry: () => startFruitRush("solo", rushState.difficulty, rushState.level),
          onExit: () => showScreen("modes"),
        });
      }
    }

    // Update confetti
    const canvas = document.getElementById("rush-confetti-canvas");
    const ctx = canvas.getContext("2d");
    if (rushState.confetti.length > 0) {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
      rushState.confetti = rushState.confetti.filter((p) => {
        p.life -= dt * 0.9;
        if (p.life <= 0) return false;
        p.x += p.vx * dt;
        p.y += p.vy * dt;
        p.vy += 680 * dt;
        ctx.globalAlpha = Math.max(0, p.life);
        ctx.fillStyle = p.color;
        ctx.beginPath();
        ctx.arc(p.x, p.y, p.r, 0, Math.PI * 2);
        ctx.fill();
        return true;
      });
      ctx.globalAlpha = 1;
    } else if (canvas.width > 0) {
      ctx.clearRect(0, 0, canvas.width, canvas.height);
    }

    if (activeScreen === "fruit-rush") {
      rushState.rafId = requestAnimationFrame(tickFruitRush);
    }
  }

  /* ---------------- GAME 2: BOTTLE SMASH ---------------- */
  const WORLD_W = 1000;
  const WORLD_H = 1400;
  const SLING_X = 500;
  const SLING_Y = 1140;
  const BALL_R = 28;
  const MAX_PULL = 185;
  const LAUNCH_POWER = 9.4;
  const GRAVITY = 1320;
  const BOTTLE_COLORS = ["#13B86C", "#1C7CFF", "#EB2F6B", "#F59E0B", "#8B5CF6"];

  const smashCanvas = document.getElementById("smash-canvas");
  const sCtx = smashCanvas.getContext("2d");

  const smash = {
    mode: "solo",
    difficulty: "medium",
    level: 1,
    playing: false,
    isP1Turn: true,
    shelves: [],
    barriers: [],
    p1Items: [],
    p2Items: [],
    ballsLeft: 6,
    p1Score: 0,
    p2Score: 0,
    rewardUsed: false,
    worldTime: 0,
    ball: { x: SLING_X, y: SLING_Y, vx: 0, vy: 0, active: false },
    dragging: false,
    dragX: SLING_X,
    dragY: SLING_Y,
    shards: [],
    explosionFlash: 0,
    scale: 1,
    ox: 0,
    oy: 0,
    rafId: null,
    lastTs: 0,
    botTimer: null,
  };

  function makeBottle(id, shelfId, relX, relBottomY, colorIdx) {
    return { id, shelfId, relX, relBottomY, kind: "bottle", color: BOTTLE_COLORS[colorIdx % BOTTLE_COLORS.length], w: 54, h: 108, smashed: false, wobble: 0 };
  }
  function makeBomb(id, shelfId, relX, relBottomY = 0) {
    return { id, shelfId, relX, relBottomY, kind: "bomb", color: "#2B2D42", w: 62, h: 68, smashed: false, wobble: 0 };
  }
  function makeDangerCan(id, shelfId, relX, relBottomY = 0) {
    return { id, shelfId, relX, relBottomY, kind: "can", color: "#EF233C", w: 52, h: 84, smashed: false, wobble: 0 };
  }

  function buildSmashLevel(level, mode) {
    if (mode !== "solo") {
      return {
        balls: 99,
        shelves: [
          { id: 1, baseX: 500, y: 430, w: 560, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 },
          { id: 2, baseX: 500, y: 690, w: 620, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 },
        ],
        barriers: [],
        items: [
          makeBottle(1, 1, -180, 0, 0),
          makeBottle(2, 1, 0, 0, 1),
          makeBottle(3, 1, 180, 0, 2),
          makeBottle(4, 2, -200, 0, 3),
          makeBottle(5, 2, -65, 0, 4),
          makeBottle(6, 2, 65, 0, 0),
          makeBottle(7, 2, 200, 0, 2),
        ],
      };
    }

    switch (Math.min(MAX_LEVELS, Math.max(1, level))) {
      case 1:
        return {
          balls: 6,
          shelves: [{ id: 1, baseX: 500, y: 560, w: 600, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 }],
          barriers: [],
          items: [makeBottle(1, 1, -190, 0, 0), makeBottle(2, 1, 0, 0, 1), makeBottle(3, 1, 190, 0, 2)],
        };
      case 2:
        return {
          balls: 6,
          shelves: [
            { id: 1, baseX: 500, y: 400, w: 460, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 },
            { id: 2, baseX: 500, y: 640, w: 540, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 },
          ],
          barriers: [],
          items: [makeBottle(1, 1, -120, 0, 3), makeBottle(2, 1, 120, 0, 4), makeBottle(3, 2, -160, 0, 0), makeBottle(4, 2, 160, 0, 2)],
        };
      case 3:
        return {
          balls: 6,
          shelves: [{ id: 1, baseX: 500, y: 520, w: 640, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 }],
          barriers: [],
          items: [makeBottle(1, 1, -230, 0, 0), makeBottle(2, 1, -110, 0, 1), makeBomb(3, 1, 0), makeBottle(4, 1, 110, 0, 2), makeBottle(5, 1, 230, 0, 3)],
        };
      case 4:
        return {
          balls: 6,
          shelves: [{ id: 1, baseX: 500, y: 580, w: 620, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 }],
          barriers: [{ x: 500, y: 750, w: 180, h: 30 }],
          items: [
            makeBottle(1, 1, -135, 0, 0), makeBottle(2, 1, 0, 0, 1), makeBottle(3, 1, 135, 0, 2),
            makeBottle(4, 1, -68, 110, 3), makeBottle(5, 1, 68, 110, 4),
          ],
        };
      case 5:
        return {
          balls: 6,
          shelves: [
            { id: 1, baseX: 500, y: 440, w: 460, h: 24, moveRange: 135, moveSpeed: 1.15, phase: 0 },
            { id: 2, baseX: 500, y: 690, w: 520, h: 24, moveRange: 0, moveSpeed: 0, phase: 0 },
          ],
          barriers: [],
          items: [makeBottle(1, 1, -130, 0, 1), makeDangerCan(2, 1, 0), makeBottle(3, 1, 130, 0, 3), makeBottle(4, 2, -160, 0, 0), makeBottle(5, 2, 160, 0, 2)],
        };
      case 6:
        return {
          balls: 6,
          shelves: [
            { id: 1, baseX: 500, y: 400, w: 540, h: 24, moveRange: 110, moveSpeed: 1.3, phase: 0 },
            { id: 2, baseX: 500, y: 660, w: 580, h: 24, moveRange: 110, moveSpeed: 1.3, phase: 3.14 },
          ],
          barriers: [{ x: 240, y: 530, w: 110, h: 26 }],
          items: [makeBottle(1, 1, -160, 0, 2), makeBottle(2, 1, 0, 0, 4), makeBomb(3, 1, 160), makeBottle(4, 2, -180, 0, 0), makeDangerCan(5, 2, 0), makeBottle(6, 2, 180, 0, 3)],
        };
      default: {
        const speed = 1.25 + (level - 7) * 0.2;
        const balls = Math.max(4, 6 - Math.floor((level - 7) / 2));
        return {
          balls,
          shelves: [
            { id: 1, baseX: 500, y: 380, w: 500, h: 24, moveRange: 145, moveSpeed: speed, phase: 0 },
            { id: 2, baseX: 500, y: 630, w: 580, h: 24, moveRange: 120, moveSpeed: speed * 0.85, phase: 2.2 },
          ],
          barriers: [{ x: 500, y: 800, w: 185, h: 28 }],
          items: [
            makeBottle(1, 1, -170, 0, level), makeBomb(2, 1, -55), makeBottle(3, 1, 60, 0, level + 1), makeBottle(4, 1, 175, 0, level + 2),
            makeBottle(5, 2, -200, 0, level + 3), makeDangerCan(6, 2, -80), makeBottle(7, 2, 60, 0, level + 4), makeBottle(8, 2, 60, 110, level), makeBomb(9, 2, 200),
          ],
        };
      }
    }
  }

  function shelfX(shelf, t) {
    return shelf.moveRange ? shelf.baseX + Math.sin(t * shelf.moveSpeed + shelf.phase) * shelf.moveRange : shelf.baseX;
  }

  function isSmashRotated() {
    return smash.mode === "1v1" && !smash.isP1Turn && smash.playing;
  }

  function stopBottleSmash() {
    smash.playing = false;
    cancelAnimationFrame(smash.rafId);
    clearTimeout(smash.botTimer);
  }

  function updateSmashHud() {
    const soloHud = document.getElementById("smash-hud-solo");
    const duelHud = document.getElementById("smash-hud-duel");
    const p1Left = smash.p1Items.filter((i) => i.kind === "bottle" && !i.smashed).length;
    const p2Left = smash.p2Items.filter((i) => i.kind === "bottle" && !i.smashed).length;
    if (smash.mode === "solo") {
      soloHud.classList.remove("hidden");
      duelHud.classList.add("hidden");
      document.getElementById("smash-level-label").textContent = `Lv ${smash.level}`;
      document.getElementById("smash-left-label").textContent = `${p1Left} left`;
      document.getElementById("smash-balls-row").innerHTML = Array.from({ length: Math.max(0, smash.ballsLeft) }, () => `<span class="ball-dot"></span>`).join("");
    } else {
      soloHud.classList.add("hidden");
      duelHud.classList.remove("hidden");
      const p1Stat = document.getElementById("smash-p1-stat");
      const p2Stat = document.getElementById("smash-p2-stat");
      p1Stat.textContent = `P1: ${p1Left}`;
      p1Stat.className = "turn-stat" + (smash.isP1Turn ? " active-p1" : "");
      p2Stat.textContent = (smash.mode === "1v1" ? "P2: " : "BOT: ") + p2Left;
      p2Stat.className = "turn-stat" + (!smash.isP1Turn ? " active-p2" : "");
      document.getElementById("smash-turn-label").textContent = smash.isP1Turn ? "P1 TURN" : (smash.mode === "1v1" ? "P2 TURN" : "BOT TURN");
    }
    const showHint = smash.playing && !smash.ball.active && !smash.dragging && (smash.mode !== "bot" || smash.isP1Turn);
    document.getElementById("smash-hint-pill").classList.toggle("hidden", !showHint);
  }

  function startBottleSmash(mode, difficulty, level) {
    stopBottleSmash();
    const data = buildSmashLevel(level, mode);
    smash.mode = mode;
    smash.difficulty = difficulty;
    smash.level = level;
    smash.playing = true;
    smash.isP1Turn = true;
    smash.shelves = data.shelves;
    smash.barriers = data.barriers;
    smash.p1Items = data.items.map((i) => ({ ...i }));
    smash.p2Items = data.items.map((i) => ({ ...i }));
    smash.ballsLeft = data.balls;
    smash.p1Score = 0;
    smash.p2Score = 0;
    smash.rewardUsed = false;
    smash.worldTime = 0;
    smash.shards = [];
    smash.explosionFlash = 0;
    smash.dragging = false;
    smash.dragX = SLING_X;
    smash.dragY = SLING_Y;
    smash.ball = { x: SLING_X, y: SLING_Y, vx: 0, vy: 0, active: false };
    updateSmashHud();
    smash.lastTs = performance.now();
    smash.rafId = requestAnimationFrame(tickBottleSmash);
  }

  function pointerToWorld(clientX, clientY) {
    const rect = smashCanvas.getBoundingClientRect();
    let px = clientX - rect.left;
    let py = clientY - rect.top;
    if (isSmashRotated()) {
      px = rect.width - px;
      py = rect.height - py;
    }
    return {
      x: (px - smash.ox) / smash.scale,
      y: (py - smash.oy) / smash.scale,
    };
  }

  smashCanvas.addEventListener("pointerdown", (e) => {
    if (!smash.playing || smash.ball.active) return;
    if (smash.mode === "bot" && !smash.isP1Turn) return;
    const pt = pointerToWorld(e.clientX, e.clientY);
    if (Math.hypot(pt.x - SLING_X, pt.y - SLING_Y) < 220) {
      smash.dragging = true;
      smash.dragX = pt.x;
      smash.dragY = pt.y;
      smashCanvas.setPointerCapture(e.pointerId);
      SoundFX.stretch();
      updateSmashHud();
    }
  });

  smashCanvas.addEventListener("pointermove", (e) => {
    if (!smash.dragging) return;
    const pt = pointerToWorld(e.clientX, e.clientY);
    let dx = pt.x - SLING_X;
    let dy = Math.max(18, pt.y - SLING_Y);
    const dist = Math.hypot(dx, dy);
    if (dist > MAX_PULL) {
      dx = (dx / dist) * MAX_PULL;
      dy = (dy / dist) * MAX_PULL;
    }
    smash.dragX = SLING_X + dx;
    smash.dragY = SLING_Y + dy;
  });

  function releaseSling() {
    if (!smash.dragging) return;
    const dist = Math.hypot(smash.dragX - SLING_X, smash.dragY - SLING_Y);
    smash.dragging = false;
    if (dist > 28) {
      const vx = (SLING_X - smash.dragX) * LAUNCH_POWER;
      const vy = (SLING_Y - smash.dragY) * LAUNCH_POWER;
      if (smash.mode === "solo") smash.ballsLeft = Math.max(0, smash.ballsLeft - 1);
      smash.ball = { x: SLING_X, y: SLING_Y, vx, vy, active: true };
      SoundFX.launch();
      Haptics.tap();
      updateSmashHud();
    }
    smash.dragX = SLING_X;
    smash.dragY = SLING_Y;
  }

  smashCanvas.addEventListener("pointerup", releaseSling);
  smashCanvas.addEventListener("pointercancel", () => {
    smash.dragging = false;
    smash.dragX = SLING_X;
    smash.dragY = SLING_Y;
  });

  function spawnShards(x, y, color, count = 14) {
    for (let i = 0; i < count; i++) {
      const a = Math.random() * Math.PI * 2;
      const spd = 180 + Math.random() * 440;
      smash.shards.push({
        x, y,
        vx: Math.cos(a) * spd,
        vy: Math.sin(a) * spd - 220,
        angle: Math.random() * Math.PI * 2,
        spin: (Math.random() - 0.5) * 12,
        size: 11 + Math.random() * 14,
        color: i % 4 === 0 ? "#FFFFFF" : color,
        life: 1,
      });
    }
  }

  function finishShot() {
    smash.ball = { x: SLING_X, y: SLING_Y, vx: 0, vy: 0, active: false };
    const p1Left = smash.p1Items.filter((i) => i.kind === "bottle" && !i.smashed).length;
    const p2Left = smash.p2Items.filter((i) => i.kind === "bottle" && !i.smashed).length;

    if (smash.mode === "solo") {
      if (p1Left === 0) {
        smash.playing = false;
        smash.p1Score += smash.ballsLeft * 250;
        const stars = smash.ballsLeft >= 3 ? 3 : smash.ballsLeft >= 1 ? 2 : 1;
        SoundFX.win();
        Haptics.win();
        recordMatchFinished("bottle_smash", "solo", smash.level, true, smash.p1Score, stars);
        showResultModal({
          headline: `Level ${smash.level} Smashed!`,
          isWin: true,
          score: smash.p1Score,
          stars,
          showNext: smash.level < MAX_LEVELS,
          onNext: () => startBottleSmash("solo", smash.difficulty, smash.level + 1),
          onRetry: () => startBottleSmash("solo", smash.difficulty, smash.level),
          onExit: () => showScreen("modes"),
        });
      } else if (smash.ballsLeft <= 0) {
        smash.playing = false;
        SoundFX.lose();
        Haptics.error();
        recordMatchFinished("bottle_smash", "solo", smash.level, false, smash.p1Score, 0);
        showResultModal({
          headline: "Out of Balls!",
          isWin: false,
          score: smash.p1Score,
          rewardLabel: !smash.rewardUsed ? "+1 Extra Ball" : null,
          onReward: () => {
            smash.rewardUsed = true;
            smash.ballsLeft = 1;
            smash.playing = true;
            updateSmashHud();
            smash.lastTs = performance.now();
            smash.rafId = requestAnimationFrame(tickBottleSmash);
          },
          onRetry: () => startBottleSmash("solo", smash.difficulty, smash.level),
          onExit: () => showScreen("modes"),
        });
      }
    } else if (p1Left === 0 || p2Left === 0) {
      smash.playing = false;
      const p1Won = p1Left === 0;
      SoundFX.win();
      Haptics.win();
      recordMatchFinished("bottle_smash", smash.mode, 1, p1Won, smash.p1Score, 0);
      showResultModal({
        headline: p1Won
          ? (smash.mode === "1v1" ? "Player 1 Wins!" : "You Smashed the Bot!")
          : (smash.mode === "1v1" ? "Player 2 Wins!" : `${smash.difficulty.toUpperCase()} Bot Wins!`),
        isWin: p1Won,
        score: smash.p1Score,
        onRetry: () => startBottleSmash(smash.mode, smash.difficulty, 1),
        onExit: () => showScreen("modes"),
      });
    } else {
      smash.isP1Turn = !smash.isP1Turn;
      if (smash.mode === "bot" && !smash.isP1Turn) scheduleSmashBot();
    }
    updateSmashHud();
  }

  function scheduleSmashBot() {
    clearTimeout(smash.botTimer);
    smash.botTimer = setTimeout(() => {
      if (!smash.playing || smash.mode !== "bot" || smash.isP1Turn) return;
      const remaining = smash.p2Items.filter((i) => i.kind === "bottle" && !i.smashed);
      if (remaining.length === 0) return;
      const target = remaining[Math.floor(Math.random() * remaining.length)];
      const shelf = smash.shelves.find((s) => s.id === target.shelfId);
      const tx = shelfX(shelf, smash.worldTime) + target.relX;
      const ty = shelf.y - shelf.h / 2 - target.relBottomY - target.h * 0.5;
      const scatter = { easy: 160, medium: 80, hard: 22 }[smash.difficulty];
      const aimX = tx + (Math.random() - 0.5) * scatter;
      const flightT = 0.66;
      const vx = (aimX - SLING_X) / flightT;
      const vy = (ty - SLING_Y - 0.5 * GRAVITY * flightT * flightT) / flightT;
      let px = SLING_X - vx / LAUNCH_POWER;
      let py = SLING_Y - vy / LAUNCH_POWER;
      const dist = Math.hypot(px - SLING_X, py - SLING_Y);
      if (dist > MAX_PULL) {
        px = SLING_X + ((px - SLING_X) / dist) * MAX_PULL;
        py = SLING_Y + ((py - SLING_Y) / dist) * MAX_PULL;
      }

      smash.dragging = true;
      let step = 0;
      const total = 12;
      const anim = () => {
        if (!smash.playing) return;
        step += 1;
        const f = step / total;
        smash.dragX = SLING_X + (px - SLING_X) * f;
        smash.dragY = SLING_Y + (py - SLING_Y) * f;
        if (step < total) {
          smash.botTimer = setTimeout(anim, 35);
        } else {
          smash.dragging = false;
          SoundFX.launch();
          smash.ball = {
            x: SLING_X,
            y: SLING_Y,
            vx: (SLING_X - smash.dragX) * LAUNCH_POWER,
            vy: (SLING_Y - smash.dragY) * LAUNCH_POWER,
            active: true,
          };
          smash.dragX = SLING_X;
          smash.dragY = SLING_Y;
        }
      };
      anim();
    }, 600);
  }

  function tickBottleSmash(ts) {
    const dt = Math.min(0.035, Math.max(0.001, (ts - smash.lastTs) / 1000));
    smash.lastTs = ts;
    smash.worldTime += dt;

    if (smash.explosionFlash > 0) smash.explosionFlash = Math.max(0, smash.explosionFlash - dt * 2.4);

    smash.shards = smash.shards.filter((s) => {
      s.life -= dt * 0.95;
      if (s.life <= 0) return false;
      s.x += s.vx * dt;
      s.y += s.vy * dt;
      s.vy += 980 * dt;
      s.angle += s.spin * dt;
      return true;
    });

    const activeItems = smash.isP1Turn ? smash.p1Items : smash.p2Items;
    activeItems.forEach((it) => { if (it.wobble > 0.01) it.wobble *= 0.86; else it.wobble = 0; });

    if (smash.ball.active && smash.playing) {
      const b = smash.ball;
      b.x += b.vx * dt;
      b.y += b.vy * dt;
      b.vy += GRAVITY * dt;

      if (b.x < BALL_R) { b.x = BALL_R; b.vx = Math.abs(b.vx) * 0.65; }
      if (b.x > WORLD_W - BALL_R) { b.x = WORLD_W - BALL_R; b.vx = -Math.abs(b.vx) * 0.65; }

      for (const bar of smash.barriers) {
        const hw = bar.w / 2 + BALL_R;
        const hh = bar.h / 2 + BALL_R;
        if (Math.abs(b.x - bar.x) <= hw && Math.abs(b.y - bar.y) <= hh) {
          b.vy = -b.vy * 0.6;
          b.vx *= 0.88;
          b.y = b.vy < 0 ? bar.y - hh - 2 : bar.y + hh + 2;
          SoundFX.clink();
          Haptics.tap();
          triggerShakeEl(document.getElementById("screen-bottle-smash"));
        }
      }

      let hitHazard = false;
      for (const it of activeItems) {
        if (it.smashed) continue;
        const shelf = smash.shelves.find((s) => s.id === it.shelfId);
        const cx = shelfX(shelf, smash.worldTime) + it.relX;
        const cy = shelf.y - shelf.h / 2 - it.relBottomY - it.h / 2;
        if (Math.abs(b.x - cx) <= it.w / 2 + BALL_R * 0.86 && Math.abs(b.y - cy) <= it.h / 2 + BALL_R * 0.82) {
          it.smashed = true;
          b.vx *= 0.84;
          b.vy *= 0.88;
          activeItems.forEach((other) => { if (!other.smashed) other.wobble = 0.22; });
          if (it.kind === "bottle") {
            SoundFX.shatter();
            Haptics.shatter();
            spawnShards(cx, cy, it.color, 14);
            triggerShakeEl(document.getElementById("screen-bottle-smash"));
            if (smash.isP1Turn) smash.p1Score += 150; else smash.p2Score += 150;
            updateSmashHud();
          } else {
            hitHazard = true;
            SoundFX.explosion();
            Haptics.explosion();
            smash.explosionFlash = 1;
            spawnShards(cx, cy, "#FFB703", 12);
            spawnShards(cx, cy, "#EF233C", 12);
            triggerShakeEl(document.getElementById("screen-bottle-smash"));
          }
        }
      }

      if (hitHazard && smash.mode === "solo") {
        smash.ball.active = false;
        smash.playing = false;
        SoundFX.lose();
        recordMatchFinished("bottle_smash", "solo", smash.level, false, smash.p1Score, 0);
        showResultModal({
          headline: "Boom! Hit a Hazard!",
          isWin: false,
          score: smash.p1Score,
          onRetry: () => startBottleSmash("solo", smash.difficulty, smash.level),
          onExit: () => showScreen("modes"),
        });
      } else {
        const allCleared = activeItems.every((i) => i.kind !== "bottle" || i.smashed);
        if (allCleared || b.y > WORLD_H + 140 || b.y < -360) {
          finishShot();
        }
      }
    }

    drawBottleSmash();
    if (activeScreen === "bottle-smash") {
      smash.rafId = requestAnimationFrame(tickBottleSmash);
    }
  }

  function drawBottleSmash() {
    const dpr = Math.min(window.devicePixelRatio || 1, 2);
    const cw = smashCanvas.clientWidth || window.innerWidth;
    const ch = smashCanvas.clientHeight || window.innerHeight;
    if (smashCanvas.width !== Math.round(cw * dpr) || smashCanvas.height !== Math.round(ch * dpr)) {
      smashCanvas.width = Math.round(cw * dpr);
      smashCanvas.height = Math.round(ch * dpr);
    }

    sCtx.save();
    sCtx.scale(dpr, dpr);

    if (isSmashRotated()) {
      sCtx.translate(cw, ch);
      sCtx.rotate(Math.PI);
    }

    const scale = Math.min(cw / WORLD_W, ch / WORLD_H);
    const ox = (cw - WORLD_W * scale) / 2;
    const oy = (ch - WORLD_H * scale) / 2;
    smash.scale = scale;
    smash.ox = ox;
    smash.oy = oy;

    const wx = (x) => ox + x * scale;
    const wy = (y) => oy + y * scale;
    const ws = (v) => v * scale;

    // Sky
    const sky = sCtx.createLinearGradient(0, 0, 0, ch);
    sky.addColorStop(0, "#38B6FF");
    sky.addColorStop(0.6, "#8CE0FF");
    sky.addColorStop(1, "#DDF6FF");
    sCtx.fillStyle = sky;
    sCtx.fillRect(0, 0, cw, ch);

    // Clouds
    const drift = (smash.worldTime * 18) % 1200;
    const drawCloud = (x, y, r) => {
      sCtx.fillStyle = "rgba(255,255,255,0.85)";
      sCtx.beginPath();
      sCtx.arc(x - r * 0.5, y + r * 0.1, r * 0.52, 0, Math.PI * 2);
      sCtx.arc(x, y, r * 0.68, 0, Math.PI * 2);
      sCtx.arc(x + r * 0.54, y + r * 0.12, r * 0.48, 0, Math.PI * 2);
      sCtx.fill();
    };
    drawCloud(wx(drift - 120), wy(210), ws(70));
    drawCloud(wx((drift + 520) % 1200 - 100), wy(150), ws(54));
    drawCloud(wx((drift + 840) % 1200 - 100), wy(290), ws(58));

    // Hills
    const hillGrad = sCtx.createLinearGradient(0, wy(1020), 0, ch);
    hillGrad.addColorStop(0, "#4CD964");
    hillGrad.addColorStop(1, "#2FA847");
    sCtx.fillStyle = hillGrad;
    sCtx.beginPath();
    sCtx.moveTo(0, ch);
    sCtx.lineTo(0, wy(1080));
    sCtx.quadraticCurveTo(cw * 0.28, wy(980), cw * 0.56, wy(1080));
    sCtx.quadraticCurveTo(cw * 0.8, wy(1150), cw, wy(1040));
    sCtx.lineTo(cw, ch);
    sCtx.closePath();
    sCtx.fill();

    const drawPlank = (cx, cy, w, h) => {
      sCtx.fillStyle = "rgba(0,0,0,0.2)";
      roundRect(sCtx, cx - w / 2 + 4, cy - h / 2 + 7, w, h, h * 0.3);
      sCtx.fill();
      const wg = sCtx.createLinearGradient(0, cy - h / 2, 0, cy + h / 2);
      wg.addColorStop(0, "#E3A869");
      wg.addColorStop(0.55, "#B9783E");
      wg.addColorStop(1, "#7B4A21");
      sCtx.fillStyle = wg;
      roundRect(sCtx, cx - w / 2, cy - h / 2, w, h, h * 0.3);
      sCtx.fill();
      sCtx.strokeStyle = "rgba(255,255,255,0.42)";
      sCtx.lineWidth = Math.max(1.5, h * 0.14);
      sCtx.beginPath();
      sCtx.moveTo(cx - w * 0.45, cy - h * 0.3);
      sCtx.lineTo(cx + w * 0.45, cy - h * 0.3);
      sCtx.stroke();
    };

    smash.barriers.forEach((b) => drawPlank(wx(b.x), wy(b.y), ws(b.w), ws(b.h)));
    smash.shelves.forEach((s) => drawPlank(wx(shelfX(s, smash.worldTime)), wy(s.y), ws(s.w), ws(s.h)));

    // Items on shelves
    const activeItems = smash.isP1Turn ? smash.p1Items : smash.p2Items;
    activeItems.forEach((it) => {
      if (it.smashed) return;
      const shelf = smash.shelves.find((s) => s.id === it.shelfId);
      const ix = wx(shelfX(shelf, smash.worldTime) + it.relX);
      const bottomY = wy(shelf.y - shelf.h / 2 - it.relBottomY);
      const iw = ws(it.w);
      const ih = ws(it.h);
      sCtx.save();
      sCtx.translate(ix, bottomY);
      sCtx.rotate(it.wobble * 0.32 * Math.sin(smash.worldTime * 30));

      if (it.kind === "bottle") {
        sCtx.beginPath();
        sCtx.moveTo(-iw * 0.44, 0);
        sCtx.lineTo(-iw * 0.44, -ih * 0.52);
        sCtx.bezierCurveTo(-iw * 0.44, -ih * 0.68, -iw * 0.2, -ih * 0.72, -iw * 0.2, -ih * 0.9);
        sCtx.lineTo(-iw * 0.22, -ih);
        sCtx.lineTo(iw * 0.22, -ih);
        sCtx.lineTo(iw * 0.2, -ih * 0.9);
        sCtx.bezierCurveTo(iw * 0.2, -ih * 0.72, iw * 0.44, -ih * 0.68, iw * 0.44, -ih * 0.52);
        sCtx.lineTo(iw * 0.44, 0);
        sCtx.closePath();
        sCtx.fillStyle = it.color;
        sCtx.fill();
        sCtx.strokeStyle = "rgba(255,255,255,0.68)";
        sCtx.lineWidth = Math.max(1.5, iw * 0.05);
        sCtx.stroke();
        sCtx.fillStyle = "rgba(255,255,255,0.58)";
        roundRect(sCtx, -iw * 0.3, -ih * 0.48, iw * 0.12, ih * 0.36, iw * 0.06);
        sCtx.fill();
        sCtx.fillStyle = "#FFD166";
        roundRect(sCtx, -iw * 0.24, -ih * 1.04, iw * 0.48, ih * 0.08, iw * 0.04);
        sCtx.fill();
      } else if (it.kind === "bomb") {
        const r = iw * 0.5;
        sCtx.strokeStyle = "#8D5524";
        sCtx.lineWidth = ws(5);
        sCtx.beginPath();
        sCtx.moveTo(0, -ih * 0.78);
        sCtx.lineTo(iw * 0.26, -ih * 1.05);
        sCtx.stroke();
        sCtx.fillStyle = "#FFB703";
        sCtx.beginPath();
        sCtx.arc(iw * 0.28, -ih * 1.06, iw * 0.14, 0, Math.PI * 2);
        sCtx.fill();
        sCtx.fillStyle = "#212529";
        sCtx.beginPath();
        sCtx.arc(0, -r, r, 0, Math.PI * 2);
        sCtx.fill();
        sCtx.strokeStyle = "#EF233C";
        sCtx.lineWidth = ws(4);
        sCtx.beginPath();
        sCtx.arc(0, -r, r * 0.24, 0, Math.PI * 2);
        sCtx.stroke();
      } else {
        sCtx.fillStyle = "#EF233C";
        roundRect(sCtx, -iw / 2, -ih, iw, ih, iw * 0.14);
        sCtx.fill();
        sCtx.fillStyle = "#FFB703";
        sCtx.fillRect(-iw / 2, -ih * 0.64, iw, ih * 0.26);
        sCtx.strokeStyle = "#162238";
        sCtx.lineWidth = ws(5);
        sCtx.beginPath();
        sCtx.moveTo(-iw * 0.18, -ih * 0.62);
        sCtx.lineTo(iw * 0.18, -ih * 0.40);
        sCtx.moveTo(iw * 0.18, -ih * 0.62);
        sCtx.lineTo(-iw * 0.18, -ih * 0.40);
        sCtx.stroke();
      }
      sCtx.restore();
    });

    // Aim trajectory dots
    const sx = wx(SLING_X);
    const sy = wy(SLING_Y);
    if (smash.dragging && Math.hypot(smash.dragX - SLING_X, smash.dragY - SLING_Y) > 28) {
      const vx = (SLING_X - smash.dragX) * LAUNCH_POWER;
      const vy = (SLING_Y - smash.dragY) * LAUNCH_POWER;
      for (let i = 1; i <= 15; i++) {
        const t = i * 0.055;
        const px = SLING_X + vx * t;
        const py = SLING_Y + vy * t + 0.5 * GRAVITY * t * t;
        if (py > WORLD_H || px < 0 || px > WORLD_W) break;
        sCtx.fillStyle = `rgba(255,255,255,${Math.max(0.16, 1 - i / 17)})`;
        sCtx.beginPath();
        sCtx.arc(wx(px), wy(py), Math.max(3, ws(10 - i * 0.35)), 0, Math.PI * 2);
        sCtx.fill();
      }
    }

    // Slingshot wood fork
    sCtx.lineCap = "round";
    sCtx.strokeStyle = "#7B4A21";
    sCtx.lineWidth = ws(30);
    sCtx.beginPath(); sCtx.moveTo(sx, sy + ws(185)); sCtx.lineTo(sx, sy + ws(56)); sCtx.stroke();
    sCtx.strokeStyle = "#B9783E";
    sCtx.lineWidth = ws(24);
    sCtx.beginPath();
    sCtx.moveTo(sx, sy + ws(64)); sCtx.lineTo(sx - ws(56), sy - ws(14));
    sCtx.moveTo(sx, sy + ws(64)); sCtx.lineTo(sx + ws(56), sy - ws(14));
    sCtx.stroke();

    const bx = smash.ball.active ? wx(smash.ball.x) : (smash.dragging ? wx(smash.dragX) : sx);
    const by = smash.ball.active ? wy(smash.ball.y) : (smash.dragging ? wy(smash.dragY) : sy);

    if (!smash.ball.active) {
      sCtx.strokeStyle = "#4A2C14";
      sCtx.lineWidth = ws(11);
      sCtx.beginPath();
      sCtx.moveTo(sx - ws(56), sy - ws(12)); sCtx.lineTo(bx, by);
      sCtx.moveTo(sx + ws(56), sy - ws(12)); sCtx.lineTo(bx, by);
      sCtx.stroke();
    }

    // Heavy metallic ball
    const br = ws(BALL_R);
    sCtx.fillStyle = "rgba(0,0,0,0.22)";
    sCtx.beginPath(); sCtx.arc(bx + br * 0.14, by + br * 0.2, br, 0, Math.PI * 2); sCtx.fill();
    const bg = sCtx.createRadialGradient(bx - br * 0.32, by - br * 0.34, br * 0.1, bx, by, br);
    bg.addColorStop(0, "#FFFFFF");
    bg.addColorStop(0.35, "#BCCCDC");
    bg.addColorStop(0.75, "#486581");
    bg.addColorStop(1, "#1E293B");
    sCtx.fillStyle = bg;
    sCtx.beginPath(); sCtx.arc(bx, by, br, 0, Math.PI * 2); sCtx.fill();

    // Idle pulse ring
    if (!smash.ball.active && !smash.dragging && smash.playing && (smash.mode !== "bot" || smash.isP1Turn)) {
      sCtx.strokeStyle = `rgba(255,255,255,${0.28 + 0.14 * Math.sin(smash.worldTime * 4)})`;
      sCtx.lineWidth = ws(4);
      sCtx.beginPath(); sCtx.arc(sx, sy, ws(56), 0, Math.PI * 2); sCtx.stroke();
    }

    // Glass shards
    smash.shards.forEach((sh) => {
      sCtx.save();
      sCtx.translate(wx(sh.x), wy(sh.y));
      sCtx.rotate(sh.angle);
      sCtx.globalAlpha = Math.max(0, sh.life);
      sCtx.fillStyle = sh.color;
      const sz = ws(sh.size);
      sCtx.beginPath();
      sCtx.moveTo(0, -sz * 0.6);
      sCtx.lineTo(-sz * 0.55, sz * 0.5);
      sCtx.lineTo(sz * 0.55, sz * 0.4);
      sCtx.closePath();
      sCtx.fill();
      sCtx.restore();
    });

    if (smash.explosionFlash > 0) {
      sCtx.fillStyle = `rgba(255,136,0,${smash.explosionFlash * 0.5})`;
      sCtx.fillRect(0, 0, cw, ch);
    }

    sCtx.restore();
  }

  function roundRect(ctx, x, y, w, h, r) {
    const rad = Math.min(r, w / 2, h / 2);
    ctx.beginPath();
    ctx.moveTo(x + rad, y);
    ctx.arcTo(x + w, y, x + w, y + h, rad);
    ctx.arcTo(x + w, y + h, x, y + h, rad);
    ctx.arcTo(x, y + h, x, y, rad);
    ctx.arcTo(x, y, x + w, y, rad);
    ctx.closePath();
  }

  /* ---------------- LAUNCH & UI WIRING ---------------- */
  function launchGame(gameId, mode, diff, level) {
    if (gameId === "fruit_rush") {
      showScreen("fruit-rush");
      startFruitRush(mode, diff, level);
    } else {
      showScreen("bottle-smash");
      startBottleSmash(mode, diff, level);
    }
  }

  document.getElementById("card-fruit-rush").onclick = () => {
    SoundFX.tap(); Haptics.tap();
    currentGame = "fruit_rush";
    document.getElementById("panel-ai-diff").classList.add("hidden");
    document.getElementById("panel-solo-levels").classList.add("hidden");
    showScreen("modes");
  };

  document.getElementById("card-bottle-smash").onclick = () => {
    SoundFX.tap(); Haptics.tap();
    currentGame = "bottle_smash";
    document.getElementById("panel-ai-diff").classList.add("hidden");
    document.getElementById("panel-solo-levels").classList.add("hidden");
    showScreen("modes");
  };

  document.getElementById("btn-modes-back").onclick = () => { SoundFX.tap(); showScreen("home"); };
  document.getElementById("btn-mode-1v1").onclick = () => { SoundFX.tap(); Haptics.tap(); launchGame(currentGame, "1v1", selectedDiff, 1); };
  document.getElementById("btn-mode-ai").onclick = () => {
    SoundFX.tap();
    document.getElementById("panel-ai-diff").classList.toggle("hidden");
    document.getElementById("panel-solo-levels").classList.add("hidden");
  };
  document.getElementById("btn-mode-solo").onclick = () => {
    SoundFX.tap();
    document.getElementById("panel-solo-levels").classList.toggle("hidden");
    document.getElementById("panel-ai-diff").classList.add("hidden");
  };

  document.querySelectorAll(".diff-btn").forEach((btn) => {
    btn.onclick = () => {
      SoundFX.tap();
      selectedDiff = btn.dataset.diff;
      document.querySelectorAll(".diff-btn").forEach((b) => b.classList.toggle("active", b === btn));
      refreshModeScreen();
    };
  });

  document.getElementById("btn-start-bot").onclick = () => {
    SoundFX.tap(); Haptics.tap();
    launchGame(currentGame, "bot", selectedDiff, 1);
  };

  document.getElementById("btn-rush-solo-back").onclick = () => { SoundFX.tap(); showScreen("modes"); };
  document.getElementById("btn-rush-duel-back").onclick = () => { SoundFX.tap(); showScreen("modes"); };
  document.getElementById("btn-smash-back").onclick = () => { SoundFX.tap(); showScreen("modes"); };
  document.getElementById("btn-smash-restart").onclick = () => {
    SoundFX.tap();
    startBottleSmash(smash.mode, smash.difficulty, smash.level);
  };

  // Settings Modal
  const settingsModal = document.getElementById("modal-settings");
  const toggleSound = document.getElementById("toggle-sound");
  const toggleVibration = document.getElementById("toggle-vibration");
  const confirmReset = document.getElementById("confirm-reset-box");

  document.getElementById("btn-open-settings").onclick = () => {
    SoundFX.tap();
    toggleSound.checked = appState.settings.sound;
    toggleVibration.checked = appState.settings.vibration;
    confirmReset.classList.add("hidden");
    settingsModal.classList.remove("hidden");
  };
  document.getElementById("btn-close-settings").onclick = () => {
    SoundFX.tap();
    settingsModal.classList.add("hidden");
  };
  settingsModal.addEventListener("click", (e) => {
    if (e.target === settingsModal) settingsModal.classList.add("hidden");
  });

  toggleSound.onchange = () => {
    appState.settings.sound = toggleSound.checked;
    saveState();
    if (toggleSound.checked) SoundFX.tap();
  };
  toggleVibration.onchange = () => {
    appState.settings.vibration = toggleVibration.checked;
    saveState();
    if (toggleVibration.checked) Haptics.tap();
  };
  document.getElementById("btn-reset-progress").onclick = () => {
    confirmReset.classList.remove("hidden");
  };
  document.getElementById("btn-cancel-reset").onclick = () => {
    confirmReset.classList.add("hidden");
  };
  document.getElementById("btn-confirm-reset").onclick = () => {
    const keepSound = appState.settings.sound;
    const keepVib = appState.settings.vibration;
    appState = defaultState();
    appState.settings.sound = keepSound;
    appState.settings.vibration = keepVib;
    saveState();
    confirmReset.classList.add("hidden");
    refreshHomeStats();
    Haptics.pop();
  };

  // Initialize Home & Register Service Worker
  refreshHomeStats();
  if ("serviceWorker" in navigator) {
    window.addEventListener("load", () => {
      navigator.serviceWorker.register("./sw.js").catch(() => {});
    });
  }
})();
