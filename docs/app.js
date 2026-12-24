(function () {
  var root = document.documentElement;
  var storageKey = "doclite-web-theme";

  function applyTheme(theme) {
    if (theme === "dark") {
      root.setAttribute("data-theme", "dark");
    } else {
      root.removeAttribute("data-theme");
    }
    var btn = document.getElementById("theme-toggle");
    if (btn) {
      btn.setAttribute("aria-pressed", theme === "dark" ? "true" : "false");
      btn.setAttribute(
        "aria-label",
        theme === "dark" ? "Switch to light theme" : "Switch to dark theme"
      );
    }
  }

  var saved = null;
  try {
    saved = localStorage.getItem(storageKey);
  } catch (e) {}
  var prefersDark =
    window.matchMedia &&
    window.matchMedia("(prefers-color-scheme: dark)").matches;
  applyTheme(saved || (prefersDark ? "dark" : "light"));

  var themeBtn = document.getElementById("theme-toggle");
  if (themeBtn) {
    themeBtn.addEventListener("click", function () {
      var next =
        root.getAttribute("data-theme") === "dark" ? "light" : "dark";
      applyTheme(next);
      try {
        localStorage.setItem(storageKey, next);
      } catch (e) {}
    });
  }

  var menuBtn = document.getElementById("menu-toggle");
  var mobileMenu = document.getElementById("mobile-menu");
  if (menuBtn && mobileMenu) {
    menuBtn.addEventListener("click", function () {
      var open = mobileMenu.classList.toggle("open");
      menuBtn.setAttribute("aria-expanded", open ? "true" : "false");
    });
    mobileMenu.querySelectorAll("a").forEach(function (link) {
      link.addEventListener("click", function () {
        mobileMenu.classList.remove("open");
        menuBtn.setAttribute("aria-expanded", "false");
      });
    });
  }

  /* Ambient animated background: stars, constellation lines, geometric ticks & glints */
  var canvas = document.getElementById("bg-canvas");
  if (!canvas || !canvas.getContext) return;
  var ctx = canvas.getContext("2d");
  if (!ctx) return;

  var reducedMotion =
    window.matchMedia &&
    window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  var width = 0;
  var height = 0;
  var dpr = 1;
  var nodes = [];
  var glints = [];
  var rafId = 0;
  var lastTime = 0;
  var pointer = { x: -9999, y: -9999, active: false };

  function isDark() {
    return root.getAttribute("data-theme") === "dark";
  }

  function buildScene() {
    var area = width * height;
    var count = Math.max(18, Math.min(32, Math.round(area / 45000)));
    nodes = [];
    var kinds = ["dot", "dot", "sparkle", "ring", "cross", "doc"];
    for (var i = 0; i < count; i++) {
      var kind = kinds[i % kinds.length];
      var speed = 0.08 + (i % 5) * 0.035;
      var angle = ((i * 137.5) % 360) * (Math.PI / 180);
      nodes.push({
        x: Math.random() * width,
        y: Math.random() * height,
        vx: Math.cos(angle) * speed,
        vy: Math.sin(angle) * speed,
        r: kind === "sparkle" ? 3.2 + (i % 3) * 1.1 : 1.4 + (i % 3) * 0.85,
        kind: kind,
        phase: Math.random() * Math.PI * 2,
        twinkle: 0.0008 + (i % 4) * 0.00035,
        rot: Math.random() * Math.PI,
        vrot: ((i % 2 === 0 ? 1 : -1) * 0.00035)
      });
    }
  }

  function resize() {
    dpr = Math.min(window.devicePixelRatio || 1, 1.5);
    width = window.innerWidth;
    height = window.innerHeight;
    canvas.width = Math.floor(width * dpr);
    canvas.height = Math.floor(height * dpr);
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    buildScene();
  }

  function drawSparkle(x, y, size, rot) {
    ctx.save();
    ctx.translate(x, y);
    ctx.rotate(rot);
    ctx.beginPath();
    ctx.moveTo(0, -size);
    ctx.quadraticCurveTo(0, 0, size, 0);
    ctx.quadraticCurveTo(0, 0, 0, size);
    ctx.quadraticCurveTo(0, 0, -size, 0);
    ctx.quadraticCurveTo(0, 0, 0, -size);
    ctx.closePath();
    ctx.fill();
    ctx.restore();
  }

  function drawCross(x, y, size, rot) {
    ctx.save();
    ctx.translate(x, y);
    ctx.rotate(rot);
    ctx.beginPath();
    ctx.moveTo(-size, 0);
    ctx.lineTo(size, 0);
    ctx.moveTo(0, -size);
    ctx.lineTo(0, size);
    ctx.stroke();
    ctx.restore();
  }

  function drawDocCorner(x, y, size, rot) {
    ctx.save();
    ctx.translate(x, y);
    ctx.rotate(rot);
    var s = size * 1.35;
    ctx.beginPath();
    ctx.moveTo(-s, -s * 0.3);
    ctx.lineTo(-s, -s);
    ctx.lineTo(s * 0.3, -s);
    ctx.stroke();
    ctx.restore();
  }

  function spawnGlint() {
    if (glints.length >= 2) return;
    var startX = Math.random() * width * 0.8 + width * 0.1;
    var startY = Math.random() * height * 0.45;
    glints.push({
      x: startX,
      y: startY,
      vx: 2.8 + Math.random() * 1.6,
      vy: 1.1 + Math.random() * 0.8,
      life: 0,
      maxLife: 48 + Math.random() * 22
    });
  }

  function render(now) {
    if (!reducedMotion && lastTime && now - lastTime < 32) {
      rafId = window.requestAnimationFrame(render);
      return;
    }
    var dt = lastTime ? Math.min(48, now - lastTime) : 32;
    lastTime = now;
    ctx.clearRect(0, 0, width, height);

    var dark = isDark();
    var starRgb = dark ? "214, 226, 255" : "29, 78, 216";
    var lineRgb = dark ? "148, 163, 184" : "100, 116, 139";
    var accentRgb = dark ? "129, 140, 248" : "79, 70, 229";

    /* Subtle drifting ambient glow orbs */
    var t = now * 0.00025;
    var ox1 = width * 0.82 + Math.cos(t) * 28;
    var oy1 = height * 0.16 + Math.sin(t * 0.8) * 24;
    var r1 = Math.min(width, height) * 0.45;
    var g1 = ctx.createRadialGradient(ox1, oy1, 0, ox1, oy1, r1);
    g1.addColorStop(0, dark ? "rgba(96, 165, 250, 0.10)" : "rgba(37, 99, 235, 0.07)");
    g1.addColorStop(1, "rgba(0,0,0,0)");
    ctx.fillStyle = g1;
    ctx.fillRect(0, 0, width, height);

    var ox2 = width * 0.16 + Math.sin(t * 0.9) * 26;
    var oy2 = height * 0.82 + Math.cos(t * 0.7) * 22;
    var r2 = Math.min(width, height) * 0.42;
    var g2 = ctx.createRadialGradient(ox2, oy2, 0, ox2, oy2, r2);
    g2.addColorStop(0, dark ? "rgba(165, 180, 252, 0.09)" : "rgba(79, 70, 229, 0.06)");
    g2.addColorStop(1, "rgba(0,0,0,0)");
    ctx.fillStyle = g2;
    ctx.fillRect(0, 0, width, height);
    var maxDist = width < 640 ? 115 : 150;
    var maxDist2 = maxDist * maxDist;

    for (var i = 0; i < nodes.length; i++) {
      var n = nodes[i];
      if (!reducedMotion) {
        n.x += n.vx * (dt * 0.06);
        n.y += n.vy * (dt * 0.06);
        n.rot += n.vrot * dt;
        n.phase += n.twinkle * dt;

        if (pointer.active) {
          var dxp = n.x - pointer.x;
          var dyp = n.y - pointer.y;
          var dp2 = dxp * dxp + dyp * dyp;
          if (dp2 > 1 && dp2 < 14400) {
            var d = Math.sqrt(dp2);
            var force = (1 - d / 120) * 0.18;
            n.x += (dxp / d) * force;
            n.y += (dyp / d) * force;
          }
        }

        if (n.x < -20) n.x = width + 20;
        else if (n.x > width + 20) n.x = -20;
        if (n.y < -20) n.y = height + 20;
        else if (n.y > height + 20) n.y = -20;
      }

      for (var j = i + 1; j < nodes.length; j++) {
        var m = nodes[j];
        var dx = n.x - m.x;
        var dy = n.y - m.y;
        var dist2 = dx * dx + dy * dy;
        if (dist2 < maxDist2) {
          var lineAlpha = (1 - Math.sqrt(dist2) / maxDist) * (dark ? 0.16 : 0.11);
          ctx.strokeStyle = "rgba(" + lineRgb + "," + lineAlpha.toFixed(3) + ")";
          ctx.lineWidth = 0.85;
          ctx.beginPath();
          ctx.moveTo(n.x, n.y);
          ctx.lineTo(m.x, m.y);
          ctx.stroke();
        }
      }

      var pulse = 0.55 + 0.45 * Math.sin(n.phase);
      var alpha = (dark ? 0.42 : 0.30) * pulse;
      var color = n.kind === "sparkle" || n.kind === "ring" ? accentRgb : starRgb;
      ctx.fillStyle = "rgba(" + color + "," + alpha.toFixed(3) + ")";
      ctx.strokeStyle = "rgba(" + color + "," + alpha.toFixed(3) + ")";
      ctx.lineWidth = 1.1;

      if (n.kind === "sparkle") {
        drawSparkle(n.x, n.y, n.r * (0.9 + 0.25 * pulse), n.rot);
      } else if (n.kind === "ring") {
        ctx.beginPath();
        ctx.arc(n.x, n.y, n.r + 1.2, 0, Math.PI * 2);
        ctx.stroke();
      } else if (n.kind === "cross") {
        drawCross(n.x, n.y, n.r + 1.3, n.rot);
      } else if (n.kind === "doc") {
        drawDocCorner(n.x, n.y, n.r + 1.2, n.rot);
      } else {
        ctx.beginPath();
        ctx.arc(n.x, n.y, n.r, 0, Math.PI * 2);
        ctx.fill();
      }
    }

    if (!reducedMotion) {
      if (Math.random() < 0.008) spawnGlint();
      for (var g = glints.length - 1; g >= 0; g--) {
        var gl = glints[g];
        gl.x += gl.vx * (dt * 0.08);
        gl.y += gl.vy * (dt * 0.08);
        gl.life += dt * 0.06;
        var p = gl.life / gl.maxLife;
        if (p >= 1) {
          glints.splice(g, 1);
          continue;
        }
        var ga = Math.sin(p * Math.PI) * (dark ? 0.36 : 0.22);
        var grad = ctx.createLinearGradient(gl.x, gl.y, gl.x - gl.vx * 18, gl.y - gl.vy * 18);
        grad.addColorStop(0, "rgba(" + starRgb + "," + ga.toFixed(3) + ")");
        grad.addColorStop(1, "rgba(" + starRgb + ",0)");
        ctx.strokeStyle = grad;
        ctx.lineWidth = 1.4;
        ctx.beginPath();
        ctx.moveTo(gl.x, gl.y);
        ctx.lineTo(gl.x - gl.vx * 18, gl.y - gl.vy * 18);
        ctx.stroke();
      }
      rafId = window.requestAnimationFrame(render);
    }
  }

  var started = false;
  function startAmbient() {
    if (started) return;
    started = true;
    resize();
    render(0);
    canvas.classList.add("ready");
    if (!reducedMotion && !document.hidden && !rafId) {
      lastTime = 0;
      rafId = window.requestAnimationFrame(render);
    }
  }

  window.addEventListener("load", function () {
    window.setTimeout(startAmbient, 2200);
  }, { once: true });

  var resizeTimer = 0;
  window.addEventListener("resize", function () {
    window.clearTimeout(resizeTimer);
    resizeTimer = window.setTimeout(function () {
      resize();
      if (reducedMotion) render(0);
    }, 150);
  });

  if (window.matchMedia && window.matchMedia("(pointer: fine)").matches) {
    window.addEventListener("pointermove", function (e) {
      pointer.x = e.clientX;
      pointer.y = e.clientY;
      pointer.active = true;
    }, { passive: true });
    window.addEventListener("pointerleave", function () {
      pointer.active = false;
    });
  }

  document.addEventListener("visibilitychange", function () {
    if (reducedMotion) return;
    if (document.hidden) {
      if (rafId) window.cancelAnimationFrame(rafId);
      rafId = 0;
    } else if (!rafId) {
      lastTime = 0;
      rafId = window.requestAnimationFrame(render);
    }
  });
})();
