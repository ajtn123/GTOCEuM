# AGENTS

Follow these rules unless explicitly instructed otherwise.

## Source control

- Use git to manage source code.
- Commit changes at appropriate intervals.
- Follow Conventional Commits for commit messages.

## Porting

- Preserve gameplay while following Minecraft 26.1.2 and NeoForge conventions. Exact behavior and UI parity are optional.
- Prefer core, an add-on, or a data pack when it can implement a feature easily. Keep fork changes focused on features that need access to the mod's internals.

## Licensing

- Preserve license terms and attributions when porting third-party code or assets.
- Add missing notices and include required notices and license texts in distributed artifacts.
- Handle clear license requirements autonomously. Report only blockers or unclear terms.
- Port features from GregTech Odyssey's GTOUtils, GTORenders and DataSyncLib into `lib/` (GTOCEuM Lib), keeping their original licenses and stating the license in each file. See `lib/README.md`.
