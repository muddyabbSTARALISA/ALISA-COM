# AlisaCompanion 0.8.1 — embedded texture / UV correction

- Source model: KKALISAVOD.bbmodel
- Texture source: the PNG embedded in that exact BBModel file (128×128)
- All 60 mesh UVs are rebuilt directly from each Blockbench face UV map.
- All 9 cube face UV rectangles are copied directly from Blockbench and point to texture 0.
- Geometry vertex coordinates and cube bounds were verified unchanged against the prior runtime export before replacement.
- No model geometry, clothing, proportions, or external WEBP texture were edited.

This archive is a build candidate. It still requires a Forge build and in-game visual validation.
