export const SELECTORS = {
  runtimeRoot: ".site-toolbar-shell",
  banner: ".site-toolbar-shell .bnr",
  navbar: ".site-toolbar-shell .project-floating-header",
  bannerTitle: ".site-toolbar-shell .bnr h2",
  firstTheme: ".light-theme-provider",
  secondTheme: ".dark-theme-provider",
  navBarItems: ".MuiToolbar-root",
  navBarIcons: ".icon-bar",
  navBarTitle: ".nav-bar-title",
  aboutBar: ".site-toolbar-shell .about-bar",
  aboutButton:
    ".site-toolbar-shell .bnr .menu-item-about .site-nav-link, .site-toolbar-shell .bnr .menu-item-about.site-nav-link",
  compactAboutButton: ".site-toolbar-shell .project-floating-header .menu-item-about",
  backButton: ".site-toolbar-shell #about-back-button",
  projectsBar: ".site-toolbar-shell .project-banner-panel",
  projectsButton:
    ".site-toolbar-shell .bnr .menu-item-projects .site-nav-link, .site-toolbar-shell .bnr .menu-item-projects.site-nav-link",
  projectsBackButton: ".site-toolbar-shell .project-panel-back",
  contentBox: "#contentbox",
  lightSwitch: ".site-toolbar-shell .light-switch",
  lightIcon: ".site-toolbar-shell #switch-button-light",
  darkIcon: ".site-toolbar-shell #switch-button-dark",
  searchToggle: ".site-toolbar-shell .search-toggle",
  iconItems: ".site-toolbar-shell .icon-items",
  searchShell: ".site-toolbar-shell .icon-search-shell",
  searchInput: ".site-toolbar-shell #site-search-input",
  searchClose: ".site-toolbar-shell #site-search-close",
  searchResults: ".site-toolbar-shell #site-search-results",
  artGallery: "#art-gallery",
  artGalleryItem: ".art-gallery-item",
  artPagePrev: "#art-page-prev",
  artPageNext: "#art-page-next",
  artPageIndicator: "#art-page-indicator",
};

export const UI = {
  navbarHeight: 68,
  navbarFadeDistance: 68,
};

// Cross-layer breakpoint contract. Matching MUI/CSS values are guarded by
// static integration tests so browser behavior cannot silently drift.
export const BREAKPOINTS = {
  xs: 400,
  compact: 580,
  sm: 600,
  contentCompact: 760,
  md: 900,
  lg: 1200,
  xl: 1536,
};
