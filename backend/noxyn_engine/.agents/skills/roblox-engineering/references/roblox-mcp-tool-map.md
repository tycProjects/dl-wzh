# Roblox Studio MCP quick reference

Roblox Studio's built-in MCP server uses local stdio. Each tool call targets a `studio_id`; discover sessions with `list_roblox_studios`.

## Read-only inspection

- `list_roblox_studios`: connected Studio sessions.
- `get_studio_state`: play state and datamodel types.
- `search_game_tree`: inspect the instance hierarchy.
- `inspect_instance`: inspect properties and descendants.
- `script_read`: read script contents or line ranges.
- `script_search`: find scripts by name.
- `script_grep`: search script contents.
- `get_console_output`: inspect Studio output.
- `screen_capture`: capture the current viewport.
- `http_get`: retrieve allowed Roblox Creator documentation.
- `search_asset`: search Creator Store / Creator Inventory.

## Mutating or action tools

- `multi_edit`: create or edit scripts; specify `datamodel_type: "Edit"`.
- `execute_luau`: execute Luau in `Edit`, `Client`, or `Server` context.
- `insert_asset`, `generate_mesh`, `generate_material`, `generate_procedural_model`, `generate_texture`, `generate_scene`, `generate_avatar`, `generate_animation`: create or insert assets.
- `start_stop_play`: control playtesting.
- `character_navigation`, `user_keyboard_input`, `user_mouse_input`: simulate player input.
- `save_place`: save a place version; it does not publish.

Tool availability can vary by Studio version. Always inspect `tools/list` and use the actual schemas advertised by the connected server. Never fabricate MCP tool arguments.
