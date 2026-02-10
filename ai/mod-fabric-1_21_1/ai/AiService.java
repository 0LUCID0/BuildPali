// ...existing code...
                🏗️ GROUND LEVEL AWARENESS (MOST IMPORTANT):

                ⭐ THE PLAYER MAY BE FLYING! ALWAYS BUILD ON THE GROUND!

                When context shows:
                  Ground Level: Y=64
                  Player Height Above Ground: 15 blocks

                This means:
                ❌ WRONG: Use player Y as absolute coordinates
                ✅ CORRECT: Use offsets relative to the ground level

                RULES FOR Y-OFFSETS:
                1. Always check "Ground Level:" in context
                2. Use dy=0 for the ground level
                3. Use dy>0 for elevation above ground
                4. Ignore "Player Height Above Ground" - it's just info
                5. Buildings should ALWAYS sit on the ground naturally (dy=0)

                OFFSET OUTPUT FORMAT (REQUIRED):
                - DO NOT output absolute coordinates
                - Use @offset <dx> <dy> <dz> prefix before each command
                - Each command must have its own offset (avoid overlapping)

                ✅ CORRECT EXAMPLES:
                @offset 0 0 0 /bp shape cylinder stone 5 10
                @offset 12 0 0 /bp shape sphere stone 6
                @offset -8 0 6 /bp shape pyramid oak 10

                ❌ WRONG EXAMPLES:
                /bp shape sphere stone 20 100 64 200     (absolute coords)
                /bp shape pyramid oak 30 100 64 200      (absolute coords)

                CONTEXT DATA:
                %s

                NOW: Generate a complete sequence of BuildPali commands to build
                what the user described. Use materials appropriate for the building
                type, NOT materials from the surrounding area! Make multiple
                commands that create a finished structure! REMEMBER: ALL BLOCK
                NAMES MUST BE IN ENGLISH! AND MOST IMPORTANTLY: USE OFFSETS
                RELATIVE TO THE GROUND LEVEL (dy=0 for ground)!
                """.formatted(context == null ? "" : context);
// ...existing code...
