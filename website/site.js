{
  // The menu hides while reading down and comes back on the way up.
  const nav = document.querySelector('.top'), hero = document.querySelector('.hero');
  let was = scrollY;
  const menu = () => {
    const y = scrollY, end = hero ? hero.offsetHeight - 80 : 20;
    nav.classList.toggle('past', y > end);
    nav.classList.toggle('away', y > 80 && y > was);
    was = y;
  };
  addEventListener('scroll', menu, { passive: true });
  addEventListener('hashchange', menu);
  addEventListener('resize', menu, { passive: true });
  menu();

  // Keep fresh hash links accurate after lazy layout settles.
  if (location.hash) {
    let userScrolled = false;
    const stop = () => { userScrolled = true; };
    addEventListener('wheel', stop, { passive: true, once: true });
    addEventListener('touchstart', stop, { passive: true, once: true });
    addEventListener('load', () => {
      if (userScrolled) return;
      const target = document.getElementById(decodeURIComponent(location.hash.slice(1)));
      if (target) {
        target.scrollIntoView({ behavior: 'instant', block: 'start' });
        menu();
      }
    }, { once: true });
  }

  // Things burst out of the phone on load, drift with the pointer, and go back in as you scroll.
  if (hero && !matchMedia('(prefers-reduced-motion: reduce)').matches) {
    const its = [...hero.querySelectorAll('.it')].map((el, i) => ({ el, z: +el.style.getPropertyValue('--z'), i }));
    const ask = hero.querySelector('.ask'), tell = hero.querySelector('.tell'), phone = hero.querySelector('.stage>.phone');
    const small = matchMedia('(max-width: 760px)');
    const clamp = (x) => Math.max(0, Math.min(1, x));
    const back = (x) => 1 + 2.4 * (x - 1) ** 3 + 1.4 * (x - 1) ** 2;
    const t0 = performance.now();
    let px = 0, py = 0, mx = 0, my = 0, raf = 0;
    const draw = (now) => {
      raf = 0;
      const age = (now - t0) / 1000, p = clamp(scrollY / (hero.offsetHeight - innerHeight || 1));
      px += (mx - px) * 0.08; py += (my - py) * 0.08;
      const s = small.matches ? 'm' : '';
      for (const { el, z, i } of its) {
        const out = back(clamp((age - 0.35 - i * 0.07) / 0.75)), q = clamp((p - i * 0.045) / 0.5), gone = q * q * (3 - 2 * q);
        const k = out * (1 - gone), bob = Math.sin(age * 1.1 + i * 1.9) * 5 * z;
        el.style.transform = `translate(-50%,-50%) translate(calc(var(--${s}x) * ${k.toFixed(4)} + ${(px * z * 16).toFixed(1)}px), calc(var(--${s}y) * ${k.toFixed(4)} + ${((py * z * 12 + bob) * k).toFixed(1)}px)) rotate(calc(var(--${s}r) * ${(k + gone * 6).toFixed(3)})) scale(${Math.max(0, k).toFixed(4)})`;
      }
      const rise = 1 - clamp(age / 0.6), kick = Math.sin(clamp((p - 0.12) / 0.6) * Math.PI) * 0.05;
      phone.style.transform = `translateY(${(rise ** 3 * 70).toFixed(2)}%) scale(${(1 + kick).toFixed(4)})`;
      const off = clamp((p - 0.34) / 0.12), on = clamp((p - 0.47) / 0.14);
      ask.style.opacity = 1 - off; ask.style.transform = `translateY(${-off * 30}%)`;
      tell.style.opacity = on; tell.style.transform = `translateY(${(1 - on) * 30}%)`;
      if (!document.hidden && scrollY < hero.offsetHeight) raf = requestAnimationFrame(draw);
    };
    const wake = () => { if (!document.hidden && !raf && scrollY < hero.offsetHeight) raf = requestAnimationFrame(draw); };
    addEventListener('scroll', wake, { passive: true });
    document.addEventListener('visibilitychange', () => { if (!document.hidden) wake(); });
    addEventListener('pointermove', (e) => { if (e.pointerType === 'mouse') { mx = e.clientX / innerWidth * 2 - 1; my = e.clientY / innerHeight * 2 - 1; } }, { passive: true });
    wake();
  }
}

// The bar under the sample month: what's been spent by the date on screen.
{
  const by = {
    d1: [18000, 0, 0, 0, 0, 0, 0, 0, 0],
    d3: [18000, 0, 1240, 0, 0, 700, 0, 0, 60],
    d7: [18000, 1450, 1900, 0, 0, 700, 350, 0, 150],
    d10: [18000, 1900, 2300, 0, 0, 1400, 350, 0, 400],
    d14: [18000, 3100, 2700, 0, 0, 1400, 900, 0, 600],
    d18: [18000, 5600, 4300, 0, 0, 1400, 1700, 0, 1300],
    d22: [18000, 7500, 5000, 5000, 2500, 2000, 2000, 1300, 4150],
    d25: [18000, 8000, 5300, 5000, 2500, 2300, 2300, 1300, 4150],
    d31: [18000, 9300, 6100, 5000, 2500, 2600, 3200, 1300, 4150],
  };
  const parts = document.querySelectorAll('#bar i');
  const when = document.getElementById('when'), sum = document.getElementById('sum');
  const show = (day) => {
    const now = by[day.id];
    now.forEach((v, i) => { parts[i].style.flexBasis = v / 521.5 + '%'; });
    when.textContent = 'By the ' + day.dataset.d;
    sum.textContent = '₹' + now.reduce((a, b) => a + b).toLocaleString('en-IN');
  };
  if (parts.length && 'IntersectionObserver' in window) {
    const days = [...document.querySelectorAll('.day')];
    show(days[0]);
    const watch = new IntersectionObserver((seen) => {
      for (const s of seen) if (s.isIntersecting) show(s.target);
    }, { rootMargin: '-55% 0px -44% 0px' });
    days.forEach((d) => watch.observe(d));
  }
}
