<script>
  import { apk, quotaRelease } from './downloads.js';
  import ProjectNav from './ProjectNav.svelte';
  import LocalePicker from './LocalePicker.svelte';
  import { messages } from './locales/index.js';

  let { project, locale = $bindable(), screens, children } = $props();
  const quota = $derived(project === 'Quota');
  const copy = $derived(messages[locale]);
  const hero = $derived(quota ? copy.quota.hero : copy.hero);
  const repository = $derived(`https://github.com/spgsroot/${project}`);
  let checking = $state(false);
  let downloadMessage = $state('');

  async function download(event) {
    closeMenu();
    if (!quota) return;
    event.preventDefault();
    if (checking) return;
    checking = true;
    downloadMessage = 'checking';
    try {
      const url = await quotaRelease();
      downloadMessage = url ? '' : 'pending';
      if (url) window.location.assign(url);
    } catch {
      downloadMessage = 'failed';
    } finally {
      checking = false;
    }
  }
  let menuOpen = $state(false);
  let currentScreen = $state('');

  const activeScreen = $derived(
    screens.find((screen) => screen.id === currentScreen) ?? screens[0]
  );

  function closeMenu() {
    menuOpen = false;
  }

  function onWindowKeydown(event) {
    if (event.key !== 'Escape' || !menuOpen) return;
    menuOpen = false;
    document.getElementById('menu-toggle')?.focus();
  }

  function onWindowPointerDown(event) {
    if (!menuOpen) return;
    if (event.target instanceof Element && event.target.closest('.site-header')) return;
    menuOpen = false;
  }

  function onScreenKeydown(event, index) {
    if (!['ArrowLeft', 'ArrowRight', 'Home', 'End'].includes(event.key)) return;
    event.preventDefault();

    let nextIndex = index;
    if (event.key === 'ArrowLeft') nextIndex = (index - 1 + screens.length) % screens.length;
    if (event.key === 'ArrowRight') nextIndex = (index + 1) % screens.length;
    if (event.key === 'Home') nextIndex = 0;
    if (event.key === 'End') nextIndex = screens.length - 1;

    currentScreen = screens[nextIndex].id;
    document.getElementById(`screen-tab-${screens[nextIndex].id}`)?.focus();
  }
</script>

<svelte:window onkeydown={onWindowKeydown} onpointerdown={onWindowPointerDown} />

<a class="skip-link" href="#main">{copy.nav.skip}</a>

<header class="site-header">
  <div class="shell header">
    <ProjectNav current={project} label={copy.quota.projects} />
    <LocalePicker bind:locale />

    <button
      class="menu-toggle"
      id="menu-toggle"
      type="button"
      aria-expanded={menuOpen}
      aria-label={menuOpen ? copy.nav.close : copy.nav.menu}
      aria-controls="site-nav"
      onclick={() => (menuOpen = !menuOpen)}
    >
      <span>{menuOpen ? copy.nav.close : copy.nav.menu}</span>
      <svg viewBox="0 0 20 20" aria-hidden="true">
        {#if menuOpen}
          <path d="M5 5l10 10M15 5L5 15" />
        {:else}
          <path d="M4 7h12M4 13h12" />
        {/if}
      </svg>
    </button>

    <nav class="nav" id="site-nav" class:is-open={menuOpen} aria-label={copy.nav.primary}>
      <a class="nav__link" href="#features" onclick={closeMenu}>{copy.nav.features}</a>
      {#if quota}
        <a class="nav__link" href="#split" onclick={closeMenu}>{copy.quota.calculator.label}</a>
      {:else}
        <a class="nav__link" href="#principles" onclick={closeMenu}>{copy.nav.principles}</a>
      {/if}
      <a
        class="nav__link nav__link--external"
        href={repository}
        target="_blank"
        rel="noopener noreferrer"
        onclick={closeMenu}
      >
        GitHub
        <svg viewBox="0 0 20 20" aria-hidden="true">
          <path d="M11.5 4.5h4v4M15.5 4.5l-7 7M15 12v3.5H4.5v-11H8" />
        </svg>
      </a>
      <a
        class="button button--compact"
        href={apk[project]}
        download
        onclick={download}
      >
        {copy.nav.download}
      </a>
    </nav>
  </div>
</header>

{#if quota}
  <div class="download-status" role="status">
    {#if downloadMessage}
      {copy.quota[downloadMessage]}
      {#if !checking}
        <button type="button" aria-label={copy.nav.close} onclick={() => (downloadMessage = '')}>×</button>
      {/if}
    {/if}
  </div>
{/if}

<main id="main" tabindex="-1">
  <section class="hero shell" aria-labelledby="hero-title">
    <div class="hero__copy">
      <h1 id="hero-title" class="hero__title">
        {hero.titleFirst}<br />
        {hero.titleSecond}<span class="accent">{copy.period}</span>
      </h1>

      <p class="hero__meta">Source Available <span aria-hidden="true">·</span> {copy.hero.localFirst}</p>

      <p class="hero__lead">
        {hero.lead}
      </p>

      <div class="hero__actions">
        {#if quota}
          <a class="button" href="#split">
            <svg viewBox="0 0 20 20" aria-hidden="true">
              <rect x="4" y="2" width="12" height="16" rx="2" />
              <path d="M7 6h6M7 10h.2M10 10h.2M13 10h.2M7 14h.2M10 14h.2M13 14h.2" />
            </svg>
            {copy.quota.calculator.cta}
          </a>
          <a class="text-link" href={apk.Quota} download onclick={download}>
            {copy.quota.download}
            <svg viewBox="0 0 20 20" aria-hidden="true">
              <path d="M10 3.5v8.5m0 0 3.2-3.2M10 12 6.8 8.8M4.5 16.5h11" />
            </svg>
          </a>
        {:else}
          <a
            class="button"
            href={apk.Peachy}
            download
          >
            <svg viewBox="0 0 20 20" aria-hidden="true">
              <path d="M10 3.5v8.5m0 0 3.2-3.2M10 12 6.8 8.8M4.5 16.5h11" />
            </svg>
            {copy.hero.download}
          </a>
          <a
            class="text-link"
            href={repository}
            target="_blank"
            rel="noopener noreferrer"
          >
            {copy.hero.source}
            <svg viewBox="0 0 20 20" aria-hidden="true">
              <path d="M11.5 4.5h4v4M15.5 4.5l-7 7M15 12v3.5H4.5v-11H8" />
            </svg>
          </a>
        {/if}
      </div>
    </div>

    <div class="capabilities-bar" id="features" tabindex="-1">
      <h2 class="visually-hidden" id="features-title">{hero.featuresTitle}</h2>
      <div class="capabilities" role="tablist" aria-label={copy.hero.chooseScreen}>
        {#each screens as screen, index (screen.id)}
          <button
            class="cap"
            id={`screen-tab-${screen.id}`}
            type="button"
            role="tab"
            aria-labelledby={`screen-label-${screen.id}`}
            aria-describedby={`screen-description-${screen.id}`}
            aria-selected={activeScreen.id === screen.id}
            aria-controls="phone-screen"
            tabindex={activeScreen.id === screen.id ? 0 : -1}
            onclick={() => (currentScreen = screen.id)}
            onkeydown={(event) => onScreenKeydown(event, index)}
          >
            <img class="cap__art" src={screen.art} alt="" decoding="async" />
            <span class="cap__body">
              <span class="cap__title" id={`screen-label-${screen.id}`}>{screen.label}</span>
              <span class="cap__text" id={`screen-description-${screen.id}`}>{screen.caption}</span>
            </span>
          </button>
        {/each}
      </div>
      <p class="capabilities-summary">{activeScreen.caption}</p>
    </div>

    <figure class="hero__visual">
      <div class="phone">
        <div class="phone__hardware" aria-hidden="true">
          <span class="phone__key phone__key--mute"></span>
          <span class="phone__key phone__key--volume"></span>
          <span class="phone__key phone__key--power"></span>
        </div>
        <div
          class="phone__screen"
          data-screen={activeScreen.id}
          id="phone-screen"
          role="tabpanel"
          aria-labelledby={`screen-tab-${activeScreen.id}`}
          tabindex="0"
        >
          {#key activeScreen.id}
            <img
              class="phone__image"
              src={activeScreen.src}
              alt={activeScreen.alt}
              decoding="async"
            />
          {/key}
        </div>
      </div>
      <figcaption class="phone__note">
        <strong>{activeScreen.label}</strong>
        <span>{activeScreen.sourceLabel ?? hero.appLabel}</span>
      </figcaption>
    </figure>
  </section>

  {@render children()}
</main>

<footer class="site-footer">
  <div class="shell footer">
    <a class="brand brand--footer" href="#main" aria-label={copy.nav.backToTop}>
      <img
        class="brand__mark"
        src={quota ? '/assets/quota.svg' : '/assets/peachy-mark.webp'}
        alt=""
        height="24"
        decoding="async"
      />
      <span class="brand__name">{project.toLowerCase()}<span class="brand__dot">.</span></span>
    </a>

    <div class="footer__meta">
      <a class="footer__link" href={quota ? '/' : '/quota/'}>{quota ? 'Peachy' : 'Quota'}</a>
      <a
        class="footer__link"
        href={repository}
        target="_blank"
        rel="noopener noreferrer"
      >
        GitHub
        <svg viewBox="0 0 20 20" aria-hidden="true">
          <path d="M11.5 4.5h4v4M15.5 4.5l-7 7M15 12v3.5H4.5v-11H8" />
        </svg>
      </a>
      <a class="footer__link" href={quota ? '/license.txt' : `${repository}/blob/main/LICENSE`}>
        {copy.footer.appLicense} · {quota ? 'PolyForm Noncommercial 1.0.0' : 'AGPL v3'}
      </a>
      {#if !quota}
        <a class="footer__link" href="/license.txt">{copy.footer.website} · PolyForm Noncommercial 1.0.0</a>
      {/if}
      <a class="footer__link" href="https://llmcrew.org/" target="_blank" rel="noopener noreferrer">
        {copy.footer.signature}
      </a>
    </div>
  </div>
</footer>

<style>
  .skip-link {
    position: absolute;
    top: 12px;
    left: 12px;
    z-index: 100;
    transform: translateY(-160%);
    padding: 10px 16px;
    border-radius: 8px;
    background: var(--text);
    color: var(--bg);
    font-size: 0.875rem;
    font-weight: 500;
    transition: transform 160ms cubic-bezier(0.16, 1, 0.3, 1);
  }

  .skip-link:focus-visible {
    transform: translateY(0);
    outline-color: var(--pink);
  }

  .accent {
    color: var(--pink);
  }

  /* Header */
  .site-header {
    position: relative;
    z-index: 20;
    border-bottom: 1px solid var(--rule);
    background: var(--bg);
  }

  .header {
    display: flex;
    align-items: center;
    justify-content: space-between;
    gap: 24px;
    min-height: 72px;
  }

  .brand {
    display: inline-flex;
    align-items: center;
    gap: 10px;
    flex: none;
    border-radius: 8px;
  }

  .brand__mark {
    width: auto;
    height: 34px;
    display: block;
  }

  .brand__name {
    font-size: 1.25rem;
    font-weight: 600;
    letter-spacing: -0.02em;
    line-height: 1;
    color: var(--text);
  }

  .brand__dot {
    color: var(--pink);
  }

  .nav {
    display: flex;
    align-items: center;
    gap: clamp(18px, 2.2vw, 32px);
  }

  .nav__link {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    font-size: 1rem;
    font-weight: 500;
    color: var(--text);
    transition: color 160ms ease;
  }

  .nav__link svg {
    width: 14px;
    height: 14px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.5;
    stroke-linecap: round;
    stroke-linejoin: round;
  }

  .nav__link:hover {
    color: var(--pink);
  }

  .menu-toggle {
    display: none;
    align-items: center;
    gap: 8px;
    min-height: 44px;
    padding: 8px 4px;
    border: 0;
    background: none;
    color: var(--text);
    font-size: 1rem;
    font-weight: 500;
    cursor: pointer;
  }

  .menu-toggle svg {
    width: 20px;
    height: 20px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.5;
    stroke-linecap: round;
  }

  /* Buttons */
  .button {
    display: inline-flex;
    align-items: center;
    justify-content: center;
    gap: 10px;
    padding: 15px 24px;
    border-radius: 12px;
    background: var(--pink);
    color: var(--ink-on-pink);
    font-size: 1rem;
    font-weight: 500;
    line-height: 1.2;
    letter-spacing: -0.01em;
    transition:
      background-color 160ms ease,
      transform 160ms ease;
  }

  .button:hover {
    background: var(--rose);
  }

  .button:active {
    transform: translateY(1px);
  }

  .button svg {
    width: 18px;
    height: 18px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.6;
    stroke-linecap: round;
    stroke-linejoin: round;
  }

  .button--compact {
    padding: 10px 18px;
    font-size: 0.95rem;
    border: 1px solid var(--rule);
    border-radius: 9px;
    background: var(--surface);
    color: var(--text);
  }

  .button--compact:hover {
    background: var(--graphite);
    color: var(--pink);
  }

  .text-link {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    min-height: 44px;
    padding: 6px 0;
    color: var(--text);
    font-size: 1rem;
    font-weight: 500;
    text-decoration: underline;
    text-decoration-color: var(--quiet);
    text-decoration-thickness: 1px;
    text-underline-offset: 5px;
    transition:
      color 160ms ease,
      text-decoration-color 160ms ease;
  }

  .text-link svg {
    width: 16px;
    height: 16px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.5;
    stroke-linecap: round;
    stroke-linejoin: round;
  }

  .text-link:hover {
    color: var(--pink);
    text-decoration-color: var(--pink);
  }

  .download-status:not(:empty) {
    position: fixed;
    z-index: 110;
    bottom: 24px;
    left: 50%;
    transform: translateX(-50%);
    display: flex;
    align-items: center;
    gap: 16px;
    padding: 14px 20px;
    width: max-content;
    max-width: min(460px, 92vw);
    background: var(--graphite);
    border: 1px solid var(--rule);
    border-radius: 16px;
    box-shadow: 0 8px 40px #0008;
  }

  .download-status button {
    border: 0;
    background: none;
    font-size: 24px;
    color: var(--pink);
    min-width: 40px;
    cursor: pointer;
  }

  /* Hero */
  .hero {
    display: grid;
    grid-template-columns: minmax(0, 1.2fr) minmax(0, 1fr);
    grid-template-areas:
      'copy visual'
      'caps caps';
    align-items: center;
    column-gap: clamp(48px, 7vw, 104px);
    /* Leave room for the header and the full tab bar, including wrapped captions. */
    grid-template-rows: 1fr max-content;
    height: min(100svh - 88px, 760px);
    min-height: min-content;
    padding-top: clamp(16px, 12svh - 70px, 44px);
  }

  .hero__copy {
    grid-area: copy;
    padding-bottom: 32px;
    min-width: 0;
  }

  .hero__title {
    font-size: clamp(2.75rem, 6.2vw, 6rem);
    line-height: 0.97;
    letter-spacing: -0.035em;
  }

  :global(html[lang='zh-CN']) .hero__title {
    line-height: 1.14;
    letter-spacing: normal;
  }

  @media (min-width: 921px) {
    :global(html[lang='ru']) .hero__title {
      font-size: clamp(2.7rem, 4.65vw, 4.25rem);
    }
  }

  .hero__meta {
    margin-top: 18px;
    color: var(--muted);
    font-size: 0.75rem;
    font-weight: 500;
    letter-spacing: 0.13em;
    text-transform: uppercase;
  }

  .hero__meta span {
    margin-inline: 4px;
    color: var(--pink);
  }

  .hero__lead {
    max-width: 44ch;
    margin-top: 16px;
    color: var(--muted);
    font-size: clamp(1.05rem, 1.3vw, 1.15rem);
    line-height: 1.6;
    text-wrap: pretty;
  }

  .hero__actions {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 14px 26px;
    margin-top: 28px;
  }

  /* Capability tabs */
  .capabilities-bar {
    grid-area: caps;
    position: relative;
    z-index: 1;
    margin-top: -12px;
    scroll-margin-block-start: min(68svh, 38rem);
    border-block: 1px solid var(--rule);
    background: var(--bg);
  }

  .capabilities {
    display: grid;
    grid-template-columns: repeat(3, minmax(0, 1fr));
  }

  .cap {
    -webkit-appearance: none;
    appearance: none;
    display: flex;
    align-items: center;
    gap: clamp(12px, 1.4vw, 20px);
    width: 100%;
    padding: 18px clamp(16px, 2vw, 28px);
    border: 0;
    border-left: 1px solid var(--rule);
    border-bottom: 2px solid transparent;
    border-radius: 0;
    background: transparent;
    color: var(--text);
    text-align: left;
    cursor: pointer;
    transition:
      background-color 160ms ease,
      border-color 160ms ease;
  }

  .cap:first-child {
    border-left: 0;
    padding-left: 0;
  }

  .cap:last-child {
    padding-right: 0;
  }

  .cap:hover {
    background: var(--surface);
  }

  .cap[aria-selected='true'] {
    background: var(--surface);
    border-bottom-color: var(--pink);
  }

  .cap__art {
    flex: none;
    width: clamp(60px, 5.6vw, 80px);
    height: clamp(60px, 5.6vw, 80px);
    object-fit: contain;
  }

  .cap__body {
    display: flex;
    flex-direction: column;
    gap: 4px;
    min-width: 0;
  }

  .cap__title {
    font-size: 1.05rem;
    font-weight: 500;
    letter-spacing: -0.015em;
    line-height: 1.3;
  }

  .cap__text {
    color: var(--muted);
    font-size: 1rem;
    line-height: 1.5;
    text-wrap: pretty;
  }

  /* Phone */
  .hero__visual {
    grid-area: visual;
    contain: size;
    display: grid;
    grid-template-rows: auto minmax(0, 1fr);
    min-height: 200px;
    align-self: stretch;
    justify-self: center;
    gap: 12px;
    width: min(100%, clamp(282px, 26vw, 338px));
    min-width: 0;
  }

  .phone {
    position: relative;
    isolation: isolate;
    width: 100%;
    padding: 5px;
    border: 1px solid #41434a;
    border-radius: 36px 36px 0 0;
    background: linear-gradient(155deg, #383a40, var(--graphite) 28%, #101114 74%, #2c2d33);
    box-shadow:
      0 28px 56px -30px #000,
      inset 0 1px 0 var(--rule-soft);
  }

  .phone__screen {
    position: relative;
    height: 100%;
    overflow: hidden;
    border-radius: 30px 30px 0 0;
    background: #08090b;
  }

  .phone__screen::after {
    content: '';
    position: absolute;
    top: 8px;
    left: 50%;
    transform: translateX(-50%);
    width: 8px;
    height: 8px;
    border: 1px solid #41434a;
    border-radius: 50%;
    background: radial-gradient(circle at 38% 35%, #383a40, var(--graphite) 42%, var(--bg) 72%);
    pointer-events: none;
  }

  .phone__image {
    display: block;
    width: 100%;
    height: 100%;
    object-fit: cover;
    object-position: center 10%;
    animation: screen-in 220ms cubic-bezier(0.16, 1, 0.3, 1);
  }

  .phone__screen[data-screen='player'] .phone__image {
    object-position: center bottom;
  }

  .phone__screen[data-screen='browser'] .phone__image {
    object-fit: contain;
  }

  .phone__screen[data-screen='split'] .phone__image {
    object-position: center 54%;
  }

  @keyframes screen-in {
    from {
      opacity: 0.35;
    }
    to {
      opacity: 1;
    }
  }

  .phone__hardware {
    position: absolute;
    inset: 0;
    pointer-events: none;
  }

  .phone__key {
    position: absolute;
    width: 3px;
    border-radius: 2px;
    background: #2e3036;
  }

  .phone__key--mute {
    top: 21%;
    left: -3px;
    height: 30px;
  }

  .phone__key--volume {
    top: 29%;
    left: -3px;
    height: 54px;
  }

  .phone__key--power {
    top: 26%;
    right: -3px;
    height: 76px;
  }

  .phone__note {
    order: -1;
    display: flex;
    flex-wrap: wrap;
    align-items: baseline;
    gap: 2px 12px;
    padding-inline: 6px;
    color: var(--muted);
    font-size: 0.875rem;
    line-height: 1.45;
  }

  .phone__note strong {
    color: var(--text);
    font-size: 1rem;
    font-weight: 500;
  }

  .capabilities-summary {
    display: none;
  }

  /* Footer */
  .site-footer {
    border-top: 1px solid var(--rule);
  }

  .footer {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    justify-content: space-between;
    gap: 20px 32px;
    padding-block: 26px;
  }

  .brand--footer .brand__mark {
    height: 24px;
  }

  .brand--footer .brand__name {
    font-size: 1.05rem;
  }

  .footer__meta {
    display: flex;
    flex-wrap: wrap;
    align-items: center;
    gap: 10px 24px;
    color: var(--quiet);
    font-size: 0.85rem;
  }

  .footer__link {
    display: inline-flex;
    align-items: center;
    gap: 6px;
    color: var(--muted);
    text-decoration: underline;
    text-decoration-color: var(--quiet);
    text-underline-offset: 4px;
    transition:
      color 160ms ease,
      text-decoration-color 160ms ease;
  }

  .footer__link:hover {
    color: var(--text);
    text-decoration-color: currentColor;
  }

  .footer__link svg {
    width: 14px;
    height: 14px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.5;
    stroke-linecap: round;
    stroke-linejoin: round;
  }

  @media (max-width: 920px) {
    .hero {
      column-gap: 24px;
    }

    .hero__copy {
      padding-block: 12px 40px;
    }

    .hero__visual {
      width: min(100%, 290px);
    }

    .cap {
      justify-content: center;
      gap: 10px;
      min-height: 60px;
      padding: 8px;
    }

    .cap:first-child,
    .cap:last-child {
      padding-inline: 4px;
    }

    .cap__art {
      width: 34px;
      height: 34px;
    }

    .cap__text {
      display: none;
    }
    .phone__note strong {
      display: none;
    }

    .capabilities-summary {
      display: grid;
      place-content: center;
      min-height: 3.5rem;
      margin: 0;
      padding: 8px 12px;
      border-top: 1px solid var(--rule);
      color: var(--muted);
      font-size: 0.95rem;
      line-height: 1.4;
      text-align: center;
      text-wrap: balance;
    }

  }

  @media (min-width: 641px) and (max-width: 920px) {
    :global(html[lang='ru']) .hero__title {
      font-size: clamp(1.875rem, 4.65vw, 2.7rem);
    }
  }

  @media (max-width: 640px) {
    .hero {
      grid-template-columns: minmax(0, 1fr);
      grid-template-areas: 'copy' 'visual' 'caps';
      grid-template-rows: max-content 1fr max-content;
      height: min(100svh - 80px, 920px);
      padding-top: 32px;
    }

    .hero__copy {
      padding: 0;
    }

    .hero__lead {
      font-size: 1rem;
      margin-top: 12px;
    }

    .hero__actions {
      margin-top: 20px;
    }

    .hero__visual {
      width: clamp(224px, 66vw, 300px);
      min-height: 180px;
      margin-top: 24px;
      gap: 8px;
    }

    .phone__note {
      justify-content: center;
      text-align: center;
      padding: 0;
    }

  }

  @media (max-width: 960px) {
    .menu-toggle {
      display: inline-flex;
    }

    .nav {
      position: absolute;
      top: 100%;
      left: 0;
      right: 0;
      display: none;
      flex-direction: column;
      align-items: stretch;
      gap: 0;
      padding: 8px var(--pad) 24px;
      max-height: calc(100dvh - 72px);
      overflow-y: auto;
      border-bottom: 1px solid var(--rule);
      background: var(--surface);
      box-shadow: 0 30px 50px -30px rgba(0, 0, 0, 0.9);
    }

    .nav.is-open {
      display: flex;
    }

    .nav__link {
      padding: 14px 0;
      border-bottom: 1px solid var(--rule-soft);
    }

    .nav .button {
      margin-top: 16px;
      padding-block: 13px;
    }
  }

  @media (max-width: 640px) {
    .header {
      min-height: 64px;
      gap: 8px;
    }

    .menu-toggle {
      min-width: 44px;
      justify-content: center;
    }

    .hero__title {
      font-size: clamp(2.6rem, 11.5vw, 3.4rem);
    }

    :global(html[lang='ru']) .hero__title {
      font-size: clamp(1.875rem, 9vw, 3.4rem);
    }

    .hero__actions {
      gap: 4px 12px;
    }

    .hero__actions .button {
      gap: 6px;
      padding: 14px;
      font-size: 0.95rem;
    }

    .text-link {
      font-size: 0.95rem;
    }

    .cap {
      flex-direction: column;
      gap: 4px;
      padding: 8px 4px;
      text-align: center;
    }

    .footer {
      flex-direction: column;
      align-items: flex-start;
    }
  }

  @media (max-width: 480px) {
    .header { gap: 4px; }
    .menu-toggle span {
      display: none;
    }
  }

  @media (pointer: coarse) {
    .nav__link, .nav .button, .footer__link {
      min-height: 44px;
    }
  }
</style>
