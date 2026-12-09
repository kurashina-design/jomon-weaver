<template>
  <!--
    Two warp threads (primary) and two weft threads, woven over and under.
    Each thread that lies on top is drawn again with a gap in the background color.
  -->
  <svg
    viewBox="0 0 64 64"
    aria-hidden="true"
    fill="none"
    stroke-linecap="round"
  >
    <g stroke-width="7">
      <path
        d="M22 8v48M42 8v48"
        stroke="var(--ui-primary)"
      />
      <path
        d="M8 22h48M8 42h48"
        stroke="currentColor"
      />
    </g>
    <g stroke-linecap="butt">
      <path
        d="M42 13v18M22 33v18"
        stroke="var(--ui-bg)"
        stroke-width="13"
      />
      <path
        d="M42 13v18M22 33v18"
        stroke="var(--ui-primary)"
        stroke-width="7"
      />
    </g>
  </svg>
</template>
