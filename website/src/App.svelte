<script>
  import FeatureTour from './FeatureTour.svelte';
  import { apk } from './downloads.js';
  import ProductPage from './ProductPage.svelte';
  import { initialLocale, messages } from './locales/index.js';

  const screenAssets = [
    { id: 'library', art: '/assets/library.webp', src: '/assets/gallery.webp' },
    { id: 'player', art: '/assets/player.webp', src: '/assets/player-screen.webp' },
    { id: 'browser', art: '/assets/browser.webp', src: '/assets/browser-nasa.webp' },
  ];

  let locale = $state(initialLocale());
  const copy = $derived(messages[locale] ?? messages.en);
  const screens = $derived(
    screenAssets.map((screen) => ({ ...screen, ...copy.screens[screen.id] }))
  );
  const principles = $derived(copy.principles.items);

  $effect(() => {
    document.documentElement.lang = locale;
    document.title = copy.meta.title;
    document.querySelector('meta[name="description"]')?.setAttribute('content', copy.meta.description);
    document.querySelector('meta[property="og:title"]')?.setAttribute('content', copy.meta.title);
    document.querySelector('meta[property="og:description"]')?.setAttribute('content', copy.meta.socialDescription);
    document.querySelector('meta[property="og:locale"]')?.setAttribute('content', copy.meta.socialLocale);
  });
</script>

<ProductPage project="Peachy" bind:locale {screens}>
  <div class="shell">
    <a class="quota-intro" href="/quota/">
      <img src="/assets/quota.svg" width="58" height="58" alt="" />
      <span><strong>{copy.quota.introTitle}</strong>{copy.quota.introText}</span>
      <span aria-hidden="true">→</span>
    </a>
  </div>

  <FeatureTour tour={copy.tour} />

  <section class="section feature-details" aria-labelledby="feature-details-title">
    <div class="shell">
      <div class="section-head">
        <h2 id="feature-details-title">{copy.featureDetails.title}</h2>
      </div>
      <div class="detail-grid">
        {#each copy.featureDetails.items as item (item.title)}
          <article class="detail">
            <h3>{item.title}</h3>
            <p>{item.text}</p>
          </article>
        {/each}
      </div>
    </div>
  </section>

  <section class="storage-section" aria-labelledby="storage-title">
    <div class="shell storage">
      <div class="storage__media">
        <img
          class="storage__image"
          src="/assets/protected-storage.webp"
          alt={copy.storage.alt}
          width="733"
          height="824"
          loading="lazy"
          decoding="async"
        />
      </div>

      <div class="storage__copy">
        <h2 id="storage-title">{copy.storage.title}</h2>
        <p class="storage__lead">
          {copy.storage.lead}
        </p>

        <ul class="storage__facts">
          <li class="storage__fact">
            <h3>{copy.storage.localTitle}</h3>
            <p>{copy.storage.localText}</p>
          </li>
          <li class="storage__fact">
            <h3>{copy.storage.networkTitle}</h3>
            <p>
              {copy.storage.networkText}
            </p>
          </li>
          <li class="storage__fact">
            <h3>{copy.storage.protectionTitle}</h3>
            <p>
              {copy.storage.protectionText}
            </p>
          </li>
        </ul>
      </div>
    </div>
  </section>

  <section class="section" id="principles" aria-labelledby="principles-title" tabindex="-1">
    <div class="shell">
      <div class="section-head">
        <h2 id="principles-title">{copy.principles.title}</h2>
        <p>
          {copy.principles.lead}
        </p>
      </div>

      <div class="detail-grid">
        {#each principles as principle (principle.title)}
          <article class="detail">
            <h3>{principle.title}</h3>
            <p>{principle.text}</p>
          </article>
        {/each}
      </div>
    </div>
  </section>

  <section class="section" id="platforms" aria-labelledby="platforms-title">
    <div class="shell">
      <div class="section-head">
        <h2 id="platforms-title">{copy.platforms.title}</h2>
        <p>{copy.platforms.lead}</p>
      </div>

      <ul class="platform-list">
        <li class="platform">
          <h3 class="platform__name">Android</h3>
          <p class="platform__scope">{copy.platforms.mainApplication}</p>
          <span class="status status--available">
            <span class="status__dot" aria-hidden="true"></span>
            {copy.platforms.available}
          </span>
          <a
            class="platform__action"
            href={apk.Peachy}
            download
          >
            {copy.nav.download}
            <svg viewBox="0 0 20 20" aria-hidden="true">
              <path d="M10 3.5v8.5m0 0 3.2-3.2M10 12 6.8 8.8M4.5 16.5h11" />
            </svg>
          </a>
        </li>

        <li class="platform">
          <h3 class="platform__name">{copy.platforms.desktop}</h3>
          <p class="platform__scope">{copy.platforms.desktopApplication}</p>
          <span class="status">
            <span class="status__dot status__dot--pending" aria-hidden="true"></span>
            {copy.platforms.planned}
          </span>
          <span class="platform__pending">{copy.platforms.noBuild}</span>
        </li>

        <li class="platform">
          <h3 class="platform__name">{copy.platforms.alternativeNetworks}</h3>
          <p class="platform__scope">Yggdrasil / Tor / I2P</p>
          <span class="status">
            <span class="status__dot status__dot--pending" aria-hidden="true"></span>
            {copy.platforms.research}
          </span>
          <span class="platform__pending">{copy.platforms.noIntegration}</span>
        </li>
      </ul>

      <p class="platform-note">
        {copy.platforms.note}
      </p>
    </div>
  </section>

  <section class="philosophy" aria-labelledby="philosophy-title">
    <div class="shell philosophy__inner">
      <h2 id="philosophy-title">
        {copy.philosophy.title}<span class="accent">{copy.period}</span>
      </h2>
      <p class="philosophy__statement">
        {copy.philosophy.statement}
      </p>
    </div>
  </section>
</ProductPage>

<style>
  .accent {
    color: var(--pink);
  }

  .quota-intro {
    display: flex;
    align-items: center;
    gap: clamp(10px, 2vw, 22px);
    margin-top: 40px;
    padding-block: 22px;
    border-block: 1px solid var(--rule);
    font-size: 1rem;
    line-height: 1.5;
    color: var(--muted);
  }

  .quota-intro strong { display: block; font-size: 1.15rem; font-weight: 500; color: var(--text); }
  .quota-intro:hover strong { color: var(--pink); }
  .quota-intro span:last-child { margin-left: auto; font-size: 1.6rem; color: var(--pink); }
  .quota-intro img { flex: none; }

  /* Storage */
  .storage-section {
    padding-block: clamp(64px, 8vw, 112px);
  }

  .storage {
    display: grid;
    grid-template-columns: minmax(0, 0.85fr) minmax(0, 1.15fr);
    align-items: center;
    gap: clamp(48px, 7vw, 104px);
  }

  .storage__media {
    display: flex;
    justify-content: center;
  }

  .storage__image {
    display: block;
    width: min(100%, 400px);
    height: auto;
    border-radius: 22px;
    box-shadow: 0 50px 90px -50px rgba(0, 0, 0, 0.85);
  }

  .storage h2 {
    max-width: 18ch;
    font-size: clamp(1.8rem, 3vw, 2.6rem);
    font-weight: 500;
    line-height: 1.08;
    letter-spacing: -0.032em;
    text-wrap: balance;
  }

  .storage__lead {
    max-width: 52ch;
    margin-top: 20px;
    color: var(--muted);
    font-size: 1rem;
    line-height: 1.65;
  }

  .storage__facts {
    margin-top: 30px;
  }

  .storage__fact {
    display: grid;
    grid-template-columns: 172px minmax(0, 1fr);
    gap: 24px;
    padding: 18px 0;
    border-top: 1px solid var(--rule);
  }

  .storage__fact:last-child {
    padding-bottom: 0;
  }

  .storage__fact h3 {
    font-size: 1rem;
    font-weight: 500;
    line-height: 1.5;
  }

  .storage__fact p {
    color: var(--muted);
    font-size: 1rem;
    line-height: 1.6;
    text-wrap: pretty;
  }

  /* Platforms */
  .platform-list {
    border-top: 1px solid var(--rule);
  }

  .platform {
    display: grid;
    grid-template-columns: minmax(0, 1.15fr) minmax(0, 1fr) auto 150px;
    align-items: center;
    gap: 24px;
    padding: 24px 0;
    border-bottom: 1px solid var(--rule);
  }

  .platform__name {
    font-size: 1.05rem;
    font-weight: 500;
    letter-spacing: -0.015em;
  }

  .platform__scope {
    color: var(--muted);
    font-size: 1rem;
  }

  .status {
    display: inline-flex;
    align-items: center;
    gap: 8px;
    justify-self: start;
    padding: 5px 12px;
    border: 1px solid var(--rule);
    border-radius: 999px;
    color: var(--muted);
    font-size: 0.8rem;
    font-weight: 500;
    letter-spacing: 0.02em;
    line-height: 1.5;
    white-space: nowrap;
  }

  .status--available {
    color: var(--pink);
    background: var(--surface);
  }

  .status__dot {
    width: 6px;
    height: 6px;
    border-radius: 50%;
    background: var(--pink);
  }

  .status__dot--pending {
    background: transparent;
    border: 1px solid var(--quiet);
  }

  .platform__action {
    display: inline-flex;
    align-items: center;
    gap: 7px;
    justify-self: end;
    color: var(--pink);
    font-size: 0.95rem;
    font-weight: 500;
    text-decoration: underline;
    text-decoration-thickness: 1px;
    text-underline-offset: 5px;
    transition:
      color 160ms ease,
      text-decoration-color 160ms ease;
  }

  .platform__action:hover {
    color: var(--rose);
    text-decoration-color: currentColor;
  }

  .platform__action svg {
    width: 16px;
    height: 16px;
    fill: none;
    stroke: currentColor;
    stroke-width: 1.6;
    stroke-linecap: round;
    stroke-linejoin: round;
  }

  .platform__pending {
    justify-self: end;
    color: var(--quiet);
    font-size: 0.9rem;
    text-align: right;
  }

  .platform-note {
    max-width: 60ch;
    margin-top: 20px;
    color: var(--quiet);
    font-size: 0.875rem;
    line-height: 1.6;
  }

  /* Philosophy */
  .philosophy {
    padding-block: clamp(72px, 9vw, 128px);
    border-top: 1px solid var(--rule);
  }

  .philosophy h2 {
    max-width: 20ch;
    font-size: clamp(2rem, 4vw, 3.25rem);
    font-weight: 500;
    line-height: 1.06;
    letter-spacing: -0.035em;
    text-wrap: balance;
  }

  .philosophy__statement {
    max-width: 30ch;
    margin-top: 26px;
    color: var(--text);
    font-size: clamp(1.1rem, 1.7vw, 1.35rem);
    line-height: 1.5;
    letter-spacing: -0.012em;
    text-wrap: pretty;
  }

  /* Responsive */
  @media (max-width: 1120px) {
    .platform {
      grid-template-columns: minmax(0, 1.1fr) minmax(0, 1fr) auto 130px;
    }
  }

  @media (max-width: 920px) {
    .storage {
      grid-template-columns: minmax(0, 0.7fr) minmax(0, 1.3fr);
      gap: 28px;
    }

    .storage__fact {
      grid-template-columns: minmax(0, 1fr);
      gap: 6px;
    }

    .platform {
      grid-template-columns: minmax(0, 1fr) auto;
      gap: 10px 20px;
    }

    .platform__name {
      grid-column: 1;
      grid-row: 1;
    }

    .platform__scope {
      grid-column: 1;
      grid-row: 2;
    }

    .status {
      grid-column: 2;
      grid-row: 1;
      justify-self: end;
    }

    .platform__action,
    .platform__pending {
      grid-column: 1 / -1;
      grid-row: 3;
      justify-self: start;
      margin-top: 4px;
      text-align: left;
    }
  }

  @media (max-width: 640px) {
    .storage {
      grid-template-columns: minmax(0, 1fr) clamp(76px, 21vw, 140px);
      gap: 18px;
    }

    .storage__copy {
      display: contents;
    }

    .storage__media {
      grid-area: 1 / 2;
    }

    .storage h2 {
      grid-area: 1 / 1;
    }

    .storage__lead, .storage__facts {
      grid-column: 1 / -1;
      margin-top: 0;
    }
  }

  @media (max-width: 480px) {
    .quota-intro { font-size: 0.9rem; }
    .quota-intro img { width: 42px; height: 42px; }
  }

  @media (pointer: coarse) {
    .platform__action {
      min-height: 44px;
    }
  }
</style>
