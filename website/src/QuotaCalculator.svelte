<script>
  let { locale, copy } = $props();
  const text = $derived(copy.calculator);
  const number = $derived(new Intl.NumberFormat(locale).format);
  const example = { balance: '96000', days: 32, amount: '1001', selected: [0, 1, 2] };
  let balance = $state(example.balance);
  let days = $state(example.days);
  let amount = $state(example.amount);
  let selected = $state(example.selected);
  let expenses = $state([]);

  const total = $derived(Number(amount));
  const spent = $derived(expenses.reduce((sum, item) => sum + item.total, 0));
  const budget = $derived(Number(balance));
  const limit = $derived(Math.floor(budget / days));
  const count = $derived(selected.length);
  const shares = $derived(count && total >= count ? selected.map((index, i) => ({
    index, amount: Math.floor(total / count) + (i < total % count ? 1 : 0),
  })) : []);
  const invalidBalance = $derived(!budget || budget < spent);
  const error = $derived(invalidBalance ? text.invalid
    : !count ? copy.empty
    : total > 0 && total < count ? copy.small
    : spent + total > budget ? text.insufficient : '');
  const preview = $derived(error ? 0 : total);
  const left = $derived(limit - spent - preview);
  const remaining = $derived(budget - spent - preview);

  function toggle(index) {
    selected = selected.includes(index) ? selected.filter(i => i !== index) : [...selected, index];
  }

  function addExpense(event) {
    event.preventDefault();
    if (!total || error) return;
    expenses.push({ total, shares });
    amount = '';
  }

  function reset() {
    balance = example.balance;
    days = example.days;
    selected = example.selected;
    amount = example.amount;
    expenses = [];
  }
</script>

<div class="calculator">
  <div class="budget">
    <label>{text.balance}
      <input name="balance" inputmode="numeric" maxlength="9" placeholder="0" value={balance}
        oninput={event => balance = event.currentTarget.value = event.currentTarget.value.replace(/\D/g, '')} />
    </label>
    <label class="period">
      <span>{text.days} <strong>{days}</strong></span>
      <input type="range" min="1" max="90" bind:value={days} aria-label={text.days} />
    </label>
    <div class="summary" aria-live="polite" aria-atomic="true" class:over={left < 0 && !invalidBalance}>
      {invalidBalance ? text.left : left < 0 ? text.over : preview ? text.after : text.left}
      <strong class="result">{invalidBalance ? '—' : number(Math.abs(left))}</strong>
      <div class="meter" aria-hidden="true">
        <span style:width={`${invalidBalance ? 0 : Math.min(100, spent / Math.max(limit, 1) * 100)}%`}></span>
        <span style:width={`${Math.min(100, preview / Math.max(limit, 1) * 100)}%`}></span>
      </div>
      <dl>
        <div><dt>{text.daily}</dt><dd>{invalidBalance ? '—' : number(limit)}</dd></div>
        <div><dt>{text.spent}</dt><dd>{number(spent)}</dd></div>
        <div><dt>{text.preview}</dt><dd>{number(preview)}</dd></div>
        <div><dt>{text.remaining}</dt><dd>{invalidBalance ? '—' : number(remaining)}</dd></div>
      </dl>
    </div>
  </div>

  <form onsubmit={addExpense}>
    <div class="receipt">
      <label>{copy.amount}
        <input name="amount" inputmode="numeric" maxlength="9" placeholder="0" value={amount}
          oninput={event => amount = event.currentTarget.value = event.currentTarget.value.replace(/\D/g, '')} />
      </label>
      <button type="button" class="clear" aria-label={text.clear} onclick={() => amount = ''}>×</button>
    </div>
    <div class="quick" role="group" aria-label={text.quick}>
      {#each [100, 500, 1000] as step}
        <button type="button" disabled={total + step > 999999999} onclick={() => amount = String(total + step)}>+{number(step)}</button>
      {/each}
    </div>
    <div class="categories">
      {#each copy.categories as category, i}
        {@const share = shares.find(item => item.index === i)}
        <button type="button" aria-pressed={selected.includes(i)} onclick={() => toggle(i)}>
          {category}
          <strong>{share ? number(share.amount) : '—'}</strong>
        </button>
      {/each}
    </div>
    <p class="hint" class:warning={error} aria-live="polite">{error || copy.explanation}</p>
    <p class="mobile-preview" class:warning={left < 0}>
      {#if !invalidBalance}
        {left < 0 ? text.over : preview ? text.after : text.left}: <strong>{number(Math.abs(left))}</strong>
      {/if}
    </p>
    <button class="add" disabled={!total || !!error}>
      {text.add}{#if total > 0} · {number(total)}{/if}
    </button>
  </form>
</div>
<div class="controls">
  <button type="button" onclick={reset}>{text.reset}</button>
  {#if expenses.length}
    <button type="button" onclick={() => expenses.pop()}>↶ {text.undo}</button>
  {/if}
</div>
{#if expenses.length}
  <h3>{text.history} · {number(spent)}</h3>
  <ul>
    {#each expenses.slice().reverse() as item}
      <li><span>{item.shares.map(share => `${copy.categories[share.index]} ${number(share.amount)}`).join(' · ')}</span><strong>−{number(item.total)}</strong></li>
    {/each}
  </ul>
{/if}

<style>
  .calculator, .controls, ul, h3 { font-variant-numeric: tabular-nums; }
  .calculator {
    display: grid;
    grid-template-columns: repeat(2, minmax(0, 1fr));
    column-gap: clamp(40px, 6vw, 88px);
    border-block: 1px solid var(--rule);
  }
  .budget, form { display: flex; flex-direction: column; padding-block: 26px; }
  label, .summary, .hint, li { color: var(--muted); }
  input { display: block; min-width: 0; width: 100%; color: var(--text); font: 500 clamp(1.7rem, 3vw, 2.2rem) var(--font); padding: 6px 0; border: 0; border-bottom: 1px solid var(--quiet); background: none; }
  input[type='range'] { accent-color: var(--pink); cursor: pointer; margin: 0; padding: 0; height: 38px; border: none; }
  .period { margin-block: 18px 12px; }
  .period span, dl div, .controls, li { display: flex; justify-content: space-between; gap: 10px; align-items: center; }
  strong, dd { font-weight: 500; color: var(--text); }
  .summary { margin-block: auto; }
  .result { display: block; color: var(--pink); font-size: clamp(2rem, 4vw, 3.25rem); letter-spacing: -0.04em; line-height: 1.3; }
  .meter { display: flex; margin-block: 16px 20px; border-radius: 8px; overflow: hidden; background: #373941; height: 9px; }
  .meter span { flex: none; background: var(--pink); transition: width 180ms ease; }
  .meter span + span { background: #b6a4d6; }
  .over .meter span { background: #ffb4ab; }
  .over .result, .warning { color: #ffb4ab; }
  dl, dd { margin: 0; }
  dl { display: grid; gap: 6px; }
  dd { white-space: nowrap; }
  dt::before { content: ''; display: inline-block; margin-right: 9px; width: 8px; height: 8px; border-radius: 50%; background: var(--quiet); }
  dl div:nth-child(2) dt::before { background: var(--pink); }
  dl div:nth-child(3) dt::before { background: #b6a4d6; }
  button { cursor: pointer; min-height: 44px; padding: 6px; border-radius: 12px; border: 1px solid transparent; background: var(--surface); }
  button:disabled { opacity: 0.45; cursor: default; }
  button:enabled:hover { border-color: var(--pink); }
  .receipt { position: relative; }
  .receipt input { padding-right: 40px; }
  .clear { position: absolute; bottom: 3px; right: 0; width: 40px; font-size: 1.5rem; line-height: 1; background: transparent; color: var(--muted); }
  .quick, .categories { display: grid; gap: 10px; }
  .quick { grid-template-columns: repeat(3, 1fr); margin: 14px 0 20px; }
  .quick button { font-size: 0.9rem; }
  .categories { grid-template-columns: repeat(2, minmax(0, 1fr)); }
  .categories button { border-color: #383a40; padding: 10px 2px; font-size: 0.95rem; }
  .categories button[aria-pressed='true'] { background: #372530; border-color: var(--pink); }
  .categories strong { display: block; color: var(--pink); }
  .hint { margin-block: 16px; font-size: 0.9rem; line-height: 1.4; }
  .mobile-preview { display: none; }
  .add { margin-top: auto; background: var(--pink); color: var(--ink-on-pink); font-weight: 500; min-height: 50px; }
  .add:enabled:hover { background: var(--rose); }
  .controls { flex-wrap: wrap; margin-top: 12px; }
  .controls button { color: var(--pink); background: transparent; }
  h3 { margin-block: 20px 10px; }
  li { border-top: 1px solid var(--rule); padding-block: 12px; }
  @media (max-width: 760px) {
    .mobile-preview { display: block; margin-bottom: 10px; }
    .calculator { grid-template-columns: minmax(0, 1fr); }
    form { border-top: 1px solid var(--rule); }
    .categories button, dl, li { font-size: 0.875rem; }
  }
</style>
