<script>
  import FeatureTour from './FeatureTour.svelte';
  import QuotaCalculator from './QuotaCalculator.svelte';
  import ProductPage from './ProductPage.svelte';
  import { initialLocale, messages } from './locales/index.js';

  let locale = $state(initialLocale());
  const copy = $derived(messages[locale].quota);
  const screenshotSuffix = $derived(locale === 'ru' ? '' : '-en');
  const screens = $derived(['home', 'split', 'analytics'].map((id, index) => ({
    id,
    ...copy.screens[index],
    src: `/assets/quota-${id}${screenshotSuffix}.webp`,
    art: `/assets/quota-${id}.svg`,
  })));

  $effect(() => {
    document.documentElement.lang = locale;
    document.querySelector('meta[name="description"]')?.setAttribute('content', copy.hero.lead);
  });
</script>

<svelte:head>
  <title>{copy.title}</title>
  <meta property="og:type" content="website" />
  <meta property="og:title" content={copy.title} />
  <meta property="og:description" content={copy.hero.lead} />
</svelte:head>

<ProductPage project="Quota" bind:locale {screens}>
  <section class="section" id="split" aria-labelledby="split-title">
    <div class="shell">
      <div class="section-head">
        <h2 id="split-title">{copy.calculator.title}</h2>
        <p>{copy.calculator.lead}</p>
      </div>
      <QuotaCalculator {locale} {copy} />
    </div>
  </section>

  <FeatureTour tour={copy.tour} />

  <section class="section feature-details" aria-labelledby="details-title">
    <div class="shell">
      <div class="section-head">
        <h2 id="details-title">{copy.features}</h2>
      </div>
      <div class="detail-grid">
        {#each copy.details as item}
          <article class="detail">
            <h3>{item.title}</h3>
            <p>{item.text}</p>
          </article>
        {/each}
      </div>
    </div>
  </section>
</ProductPage>

<style>
  #split { border-top: 0; }
  .feature-details { border-top: 1px solid var(--rule); padding-bottom: 64px; }
</style>
