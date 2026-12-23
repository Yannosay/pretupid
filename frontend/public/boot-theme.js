(function () {
  try {
    var stored = JSON.parse(localStorage.getItem('pretupid-settings') || '{}');
    var current = stored.version >= 2;
    var root = document.documentElement;
    root.dataset.theme = stored.theme === 'light' ? 'light' : 'dark';
    if (root.dataset.theme === 'dark' && /^(deepslate|obsidian|black|nether|warped)$/.test(stored.palette)) {
      if (current || stored.palette !== 'deepslate') root.dataset.palette = stored.palette;
    }
    if (typeof stored.accentColor === 'string' && /^#[0-9a-fA-F]{6}$/.test(stored.accentColor)) {
      if (current || stored.accentColor.toLowerCase() !== '#4a9eff') root.style.setProperty('--boot-accent', stored.accentColor);
    }
  } catch (error) {
    document.documentElement.dataset.theme = 'dark';
  }
})();
