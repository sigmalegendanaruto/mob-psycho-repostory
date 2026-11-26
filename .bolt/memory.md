# Project memory

## Product intent & audience

- Minecraft Fabric mod project named **esper-breakpoint** (version 1.0.0).
- Target game version: **Minecraft 1.20.1**.
- Requires **Fabric Loader** and **Fabric API** as runtime dependencies.
- User is a Russian-speaking mod user/creator; communicates in Russian.

## Brand personality & voice

- Assistant communicates in Russian (user's language).
- Practical, step-by-step guidance tone with technical specifics.

## Visual design & UX direction

- N/A (Minecraft mod project; no UI/visual design context yet).

## Decisions, constraints & rationale

- Project root path: `esper-mod/esper/` (Gradle-based Fabric mod).
- Built JAR output: `esper-mod/esper/build/libs/esper-breakpoint-1.0.0.jar`.
- Fallback plan: copy final JAR to project root with a simple name (e.g. `esper-breakpoint-1.0.0.jar`) for easier download, since `build/` folder may be hidden in Bolt file panel.
- Install path for end user: `.minecraft/mods/`.

## Open questions & assumptions

- Mod functionality/features not yet specified beyond the name "breakpoint."
- Assumed build tool is Gradle (standard for Fabric mods).
- No `.bolt/prompt` file present; all context is inferred from conversation.