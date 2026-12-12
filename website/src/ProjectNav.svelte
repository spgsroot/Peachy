<script>
  let { current, label } = $props();
  const projects = [
    { name: 'Peachy', href: '/', icon: '/assets/peachy-mark.webp' },
    { name: 'Quota', href: '/quota/', icon: '/assets/quota.svg' },
  ];
</script>

<nav aria-label={label}>
  {#each projects as project}
    {@const active = project.name === current}
    <a href={active ? '#main' : project.href} aria-current={active ? 'page' : undefined}>
      <img src={project.icon} alt="" />
      {project.name}{#if active}<span>.</span>{/if}
    </a>
  {/each}
</nav>

<style>
  nav, a { display: flex; align-items: center; }
  nav { gap: 16px; }
  nav::before { content: ''; order: 1; height: 22px; border-left: 1px solid var(--rule); }
  a:last-child { order: 2; }
  a { min-height: 44px; font-size: 1.15rem; font-weight: 500; color: var(--muted); letter-spacing: -0.02em; text-transform: lowercase; }
  a[aria-current] { color: var(--text); font-weight: 600; }
  a:hover, span { color: var(--pink); }
  img { height: 34px; margin-right: 8px; }
  a:last-child img { height: 42px; margin: 0 4px 0 -6px; }
  @media (max-width: 600px) {
    nav { gap: 9px; }
    img { display: none; }
  }
  @media (max-width: 380px) {
    nav { gap: 6px; }
    a { font-size: 1rem; }
  }
</style>
