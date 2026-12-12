<script>
  // Inline only these bundled drawings so motion preferences apply inside SVG too.
  const drawings = import.meta.glob('./art/*.svg', { eager: true, query: '?raw', import: 'default' });
  let { tour } = $props();
  let selected = $state(0);
  let visible = $state(false);

  function reveal(node) {
    const observer = new IntersectionObserver(([entry]) => {
      if (!entry.isIntersecting) return;
      visible = true;
      observer.disconnect();
    });
    observer.observe(node);
    return { destroy: () => observer.disconnect() };
  }
</script>

<section class="section" aria-labelledby="tour-title">
  <div class="shell story">
    <h2 id="tour-title">{tour.title}</h2>
    <div class="art" aria-hidden="true" use:reveal>
      {#if visible}
        {#key selected}
          {@html drawings[`./art/${tour.items[selected].id}.svg`]}
        {/key}
      {/if}
    </div>
    <div class="steps">
      {#each tour.items as item, index (item.id)}
        <div class:active={index === selected}>
          <h3>
            <button
              type="button"
              aria-controls={`tour-${item.id}`}
              aria-expanded={index === selected}
              aria-disabled={index === selected}
              onclick={() => (selected = index)}
            >
              <span aria-hidden="true">0{index + 1}</span>
              {item.title}
              <svg viewBox="0 0 20 20" aria-hidden="true">
                <path d="M3 10H17" />
                {#if selected !== index}<path d="M10 3V17" />{/if}
              </svg>
            </button>
          </h3>
          <p id={`tour-${item.id}`} hidden={selected !== index}>{item.text}</p>
        </div>
      {/each}
    </div>
  </div>
</section>

<style>
  .story {
    display: grid;
    grid-template-columns: minmax(0, 1fr) minmax(0, 1fr);
    grid-template-areas: 'title art' 'steps art';
    align-items: center;
    gap: 30px clamp(36px, 7vw, 108px);
  }
  h2 {
    grid-area: title;
    align-self: end;
    font-size: clamp(1.9rem, 3.4vw, 3rem);
    letter-spacing: -0.035em;
    line-height: 1.1;
    text-wrap: balance;
  }
  .art {
    grid-area: art;
    aspect-ratio: 600 / 470;
    width: 100%;
    max-width: 650px;
    margin-inline: auto;
    background: radial-gradient(ellipse at 50% 48%, #432e395e, transparent 69%);
  }
  .art :global(svg) { display: block; width: 100%; height: auto; }
  .steps { grid-area: steps; align-self: start; border-bottom: 1px solid var(--rule); }
  button {
    width: 100%;
    padding: 18px 0;
    display: grid;
    grid-template-columns: 2rem 1fr 20px;
    gap: 10px;
    align-items: center;
    background: none;
    border: 0;
    border-top: 1px solid var(--rule);
    font-size: clamp(1.06rem, 1.45vw, 1.3rem);
    line-height: 1.35;
    text-align: left;
    color: #ceced4;
    cursor: pointer;
    transition: color 180ms ease;
  }
  .active button { color: var(--text); cursor: default; }
  span { font-size: 0.82rem; font-variant-numeric: tabular-nums; color: var(--quiet); }
  svg { stroke: currentColor; stroke-width: 1.5; stroke-linecap: round; }
  button:hover, .active span, .active svg { color: var(--pink); }
  p { color: var(--muted); padding: 0 8px 26px 42px; max-width: 58ch; }
  @media (prefers-reduced-motion: no-preference) {
    .art :global(svg), .active p { animation: arrive 360ms ease-out; }
    @keyframes arrive { from { opacity: 0; transform: translateY(8px); } }
  }
  @media (max-width: 820px) {
    .story { grid-template-columns: 1fr; grid-template-areas: 'title' 'art' 'steps'; gap: 14px; }
    .art { max-width: min(440px, 62svh); }
    p { padding-left: 0; }
  }
</style>
