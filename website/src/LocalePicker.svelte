<script>
  import { languages, messages, rememberLocale } from './locales/index.js';

  let { locale = $bindable() } = $props();
  const copy = $derived(messages[locale] ?? messages.en);

  function changeLocale(event) {
    const selected = event.currentTarget.value;
    if (!Object.hasOwn(messages, selected)) return;
    locale = selected;
    rememberLocale(selected);
  }
</script>

<label class="locale-picker">
  <span class="visually-hidden">{copy.nav.language}</span>
  <select class="locale-select" value={locale} onchange={changeLocale}>
    {#each languages as language (language.id)}
      <option value={language.id} lang={language.id}>{language.label}</option>
    {/each}
  </select>
</label>

<style>
  .locale-picker {
    display: inline-flex;
    align-items: center;
    margin-inline-start: auto;
  }

  .locale-select {
    min-height: 44px;
    padding: 8px 10px;
    border: 1px solid transparent;
    border-radius: 9px;
    background: var(--bg);
    color: var(--text);
    font: inherit;
    font-size: 1rem;
    cursor: pointer;
    transition: border-color 160ms ease;
  }

  .locale-select:hover {
    border-color: var(--muted);
  }

  .locale-select:focus-visible {
    outline: 2px solid var(--pink);
    outline-offset: 3px;
  }

  @media (max-width: 480px) {
    .locale-select { padding-inline: 3px; font-size: 0.875rem; }
  }
</style>
