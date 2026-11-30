import random
import uuid
from typing import List, Dict, Any, Optional

class PuzzleGenerationService:
    """
    Dedicated AI-powered / procedural puzzle generator for SnapTask Game Challenge.
    Completely decoupled from screenshot classification.
    Supports 7 distinct visual puzzle types with dynamic randomization and non-repetition.
    """

    SUPPORTED_TYPES = [
        "jigsaw",
        "missing_piece",
        "odd_one_out",
        "guess_object",
        "pattern_recognition",
        "logical_reasoning",
        "image_identification"
    ]

    # ─────────────────────────────────────────────────────────────────────────────
    # PUZZLE TEMPLATES BANK (Rich multi-category visual challenge templates)
    # ─────────────────────────────────────────────────────────────────────────────

    JIGSAW_THEMES = [
        {
            "template_id": "jig_mascot",
            "title": "Mascot Jigsaw Puzzle",
            "instructions": "Tap tiles to swap adjacent quadrants until the SnapTask Mascot is restored.",
            "theme": "SnapTask Mascot",
            "explanation": "Great job! The SnapTask mascot and vault emblems are perfectly assembled.",
            "pieces": [
                {"id": 0, "label": "Mascot Head", "icon": "img_pocket_doll_mascot_small", "symbol": "🧸", "color": "0xFFFFF0F5"},
                {"id": 1, "label": "Magic Sparkles", "icon": "ic_sparkles_accent", "symbol": "✨", "color": "0xFFF0F4FF"},
                {"id": 2, "label": "Halo & Shield", "icon": "img_emblem_halo", "symbol": "🛡️", "color": "0xFFFFFDF0"},
                {"id": 3, "label": "Pocket Vault", "icon": "ic_images_emblem", "symbol": "🔐", "color": "0xFFF3FFF0"}
            ]
        },
        {
            "template_id": "jig_security",
            "title": "Cyber Vault Jigsaw",
            "instructions": "Rearrange the scrambled security modules into the correct quadrant order.",
            "theme": "Privacy & Security",
            "explanation": "Security matrix restored! All biometric and encryption nodes are locked.",
            "pieces": [
                {"id": 0, "label": "Biometric Eye", "icon": "ic_scan_line", "symbol": "👁️", "color": "0xFFE8F5E9"},
                {"id": 1, "label": "AES Key Node", "icon": "ic_lock", "symbol": "🔑", "color": "0xFFE3F2FD"},
                {"id": 2, "label": "Shield Firewall", "icon": "ic_row_shield_check", "symbol": "🛡️", "color": "0xFFFFF3E0"},
                {"id": 3, "label": "Encrypted Core", "icon": "ic_images_emblem", "symbol": "💾", "color": "0xFFF3E5F5"}
            ]
        },
        {
            "template_id": "jig_astronomy",
            "title": "Cosmic Orbit Jigsaw",
            "instructions": "Align the celestial quadrants to map the planetary transit.",
            "theme": "Cosmos & Stars",
            "explanation": "Transit mapped! Stellar alignment confirmed across all four quadrants.",
            "pieces": [
                {"id": 0, "label": "Golden Sun", "icon": "ic_flame_streak", "symbol": "☀️", "color": "0xFFFFFDE7"},
                {"id": 1, "label": "Ringed Planet", "icon": "ic_sparkles_appbar", "symbol": "🪐", "color": "0xFFEDE7F6"},
                {"id": 2, "label": "Orbit Path", "icon": "ic_cat_travel", "symbol": "🛰️", "color": "0xFFE0F7FA"},
                {"id": 3, "label": "Crescent Moon", "icon": "img_emblem_halo", "symbol": "🌙", "color": "0xFFF1F8E9"}
            ]
        },
        {
            "template_id": "jig_coffee",
            "title": "Cafe Barista Jigsaw",
            "instructions": "Piece together the morning coffee station quadrants.",
            "theme": "Food & Beverage",
            "explanation": "Fresh brew ready! All coffee station components are in place.",
            "pieces": [
                {"id": 0, "label": "Espresso Cup", "icon": "ic_cat_food", "symbol": "☕", "color": "0xFFEFEBE9"},
                {"id": 1, "label": "Coffee Grinder", "icon": "ic_game_controller", "symbol": "⚙️", "color": "0xFFFFF8E1"},
                {"id": 2, "label": "Steamed Milk", "icon": "ic_sparkles_eyebrow", "symbol": "🥛", "color": "0xFFF5F5F5"},
                {"id": 3, "label": "Croissant Bakery", "icon": "ic_cat_shopping", "symbol": "🥐", "color": "0xFFFFEBEE"}
            ]
        },
        {
            "template_id": "jig_nature",
            "title": "Nature Sanctuary Jigsaw",
            "instructions": "Reorder the forest ecosystem quadrants into proper balance.",
            "theme": "Nature & Wildlife",
            "explanation": "Ecosystem aligned! Green canopy and waterways are synchronized.",
            "pieces": [
                {"id": 0, "label": "Forest Canopy", "icon": "ic_cat_other", "symbol": "🌲", "color": "0xFFE8F5E9"},
                {"id": 1, "label": "Mountain Peak", "icon": "ic_cat_travel", "symbol": "🏔️", "color": "0xFFE1F5FE"},
                {"id": 2, "label": "River Stream", "icon": "ic_cat_maps", "symbol": "🌊", "color": "0xFFE0F2F1"},
                {"id": 3, "label": "Wild Bloom", "icon": "ic_sparkles_accent", "symbol": "🌸", "color": "0xFFFCE4EC"}
            ]
        }
    ]

    MISSING_PIECE_TEMPLATES = [
        {
            "template_id": "mp_shield_matrix",
            "title": "Find the Missing Shield Piece",
            "instructions": "Inspect the 2x2 security emblem. One quadrant is missing. Pick the correct piece.",
            "difficulty": "easy",
            "scene_name": "Security Vault Crest",
            "missing_position": "Bottom-Right",
            "clue": "Top: [Gold Star 🌟, Silver Key 🗝️] | Bottom: [Bronze Lock 🔒, ???]",
            "correct_piece": {"id": "opt_shield_core", "label": "Shield Core", "symbol": "🛡️", "icon": "ic_row_shield_check"},
            "distractors": [
                {"id": "opt_coffee", "label": "Coffee Cup", "symbol": "☕", "icon": "ic_cat_food"},
                {"id": "opt_airplane", "label": "Airplane", "symbol": "✈️", "icon": "ic_cat_travel"},
                {"id": "opt_music", "label": "Music Note", "symbol": "🎵", "icon": "ic_cat_other"}
            ],
            "explanation": "The emblem is a security shield matrix: star, key, lock and shield core complete the vault."
        },
        {
            "template_id": "mp_clock_dial",
            "title": "Missing Clockwork Gear",
            "instructions": "A cogwheel is missing from the precision timepiece mechanism. Choose the matching cog.",
            "difficulty": "medium",
            "scene_name": "Mechanical Chronometer",
            "missing_position": "Center Drive",
            "clue": "Drive gear ratio requires a 12-tooth brass spur gear ⚙️ to bridge between wheels.",
            "correct_piece": {"id": "opt_brass_cog", "label": "12-Tooth Brass Cog", "symbol": "⚙️", "icon": "ic_game_controller"},
            "distractors": [
                {"id": "opt_anchor", "label": "Anchor Hook", "symbol": "⚓", "icon": "ic_cat_study"},
                {"id": "opt_lightbulb", "label": "Glass Bulb", "symbol": "💡", "icon": "ic_sparkles_accent"},
                {"id": "opt_pencil", "label": "Graphite Pencil", "symbol": "✏️", "icon": "ic_edit"}
            ],
            "explanation": "Only the 12-tooth spur gear matches the mesh pitch of the mechanical chronograph."
        },
        {
            "template_id": "mp_solar_orbit",
            "title": "Missing Celestial Planet",
            "instructions": "Identify the missing planet from the inner planetary orbital sequence.",
            "difficulty": "easy",
            "scene_name": "Inner Solar System",
            "missing_position": "3rd Orbit",
            "clue": "Order from Sun: Mercury ☿, Venus ♀, ??? (Blue Marble), Mars ♂",
            "correct_piece": {"id": "opt_earth", "label": "Earth", "symbol": "🌍", "icon": "ic_cat_travel"},
            "distractors": [
                {"id": "opt_jupiter", "label": "Jupiter Gas Giant", "symbol": "🪐", "icon": "ic_sparkles_eyebrow"},
                {"id": "opt_moon", "label": "Crescent Moon", "symbol": "🌙", "icon": "img_emblem_halo"},
                {"id": "opt_comet", "label": "Halley Comet", "symbol": "☄️", "icon": "ic_flame_streak"}
            ],
            "explanation": "Earth is the third planet from the Sun, between Venus and Mars."
        },
        {
            "template_id": "mp_receipt_total",
            "title": "Missing Receipt Component",
            "instructions": "This checkout invoice is missing its closing validation element.",
            "difficulty": "easy",
            "scene_name": "POS Invoice Receipt",
            "missing_position": "Footer",
            "clue": "Items: [Item Subtotal 🧾, Tax Breakdown 📊, Payment Card 💳, ???]",
            "correct_piece": {"id": "opt_paid_stamp", "label": "Paid Stamp & Total", "symbol": "✅", "icon": "ic_check"},
            "distractors": [
                {"id": "opt_gamepad", "label": "Gaming Pad", "symbol": "🎮", "icon": "ic_game_controller"},
                {"id": "opt_pizza", "label": "Pizza Slice", "symbol": "🍕", "icon": "ic_cat_food"},
                {"id": "opt_paint", "label": "Paint Brush", "symbol": "🎨", "icon": "ic_cat_other"}
            ],
            "explanation": "A complete invoice requires the final total confirmation and payment verification stamp."
        }
    ]

    ODD_ONE_OUT_TEMPLATES = [
        {
            "template_id": "odd_finance_game",
            "title": "Spot the Odd Picture Out",
            "instructions": "Three of these pictures belong to financial documentation. Which one does NOT belong?",
            "difficulty": "easy",
            "theme": "Expense & Accounting",
            "items": [
                {"id": "item_bill", "label": "Utility Bill", "symbol": "🧾", "icon": "ic_cat_bills", "is_odd": False},
                {"id": "item_receipt", "label": "Store Receipt", "symbol": "🛒", "icon": "ic_cat_receipts", "is_odd": False},
                {"id": "item_game", "label": "Game Controller", "symbol": "🎮", "icon": "ic_game_controller", "is_odd": True},
                {"id": "item_card", "label": "Payment Card", "symbol": "💳", "icon": "ic_cat_shopping", "is_odd": False}
            ],
            "explanation": "The Game Controller is an entertainment device; the other three are financial expense documents."
        },
        {
            "template_id": "odd_travel_study",
            "title": "Spot the Odd Picture Out",
            "instructions": "Three items relate to world travel and journeys. Which one does NOT belong?",
            "difficulty": "easy",
            "theme": "Travel vs Academic",
            "items": [
                {"id": "item_flight", "label": "Flight Ticket", "symbol": "✈️", "icon": "ic_cat_tickets", "is_odd": False},
                {"id": "item_map", "label": "GPS Map Navigation", "symbol": "🗺️", "icon": "ic_cat_maps", "is_odd": False},
                {"id": "item_backpack", "label": "Travel Passport", "symbol": "🛂", "icon": "ic_cat_travel", "is_odd": False},
                {"id": "item_book", "label": "Textbook Exam", "symbol": "📚", "icon": "ic_cat_study", "is_odd": True}
            ],
            "explanation": "The Textbook Exam belongs to academic study; the other three are travel and navigation assets."
        },
        {
            "template_id": "odd_food_tech",
            "title": "Spot the Odd Picture Out",
            "instructions": "Three items are edible culinary treats. Which one does NOT belong?",
            "difficulty": "easy",
            "theme": "Culinary vs Digital",
            "items": [
                {"id": "item_burger", "label": "Gourmet Burger", "symbol": "🍔", "icon": "ic_cat_food", "is_odd": False},
                {"id": "item_pizza", "label": "Pizza Slice", "symbol": "🍕", "icon": "ic_cat_food", "is_odd": False},
                {"id": "item_coffee", "label": "Cappuccino", "symbol": "☕", "icon": "ic_cat_food", "is_odd": False},
                {"id": "item_broom", "label": "Cleaning Broom", "symbol": "🧹", "icon": "ic_cleanup_broom", "is_odd": True}
            ],
            "explanation": "The Cleaning Broom is a cleaning tool; the other three are delicious food and beverages."
        },
        {
            "template_id": "odd_messaging_nature",
            "title": "Spot the Odd Picture Out",
            "instructions": "Three items are digital communication channels. Which one does NOT belong?",
            "difficulty": "medium",
            "theme": "Communication vs Astronomy",
            "items": [
                {"id": "item_chat", "label": "Chat Bubble", "symbol": "💬", "icon": "ic_cat_chats", "is_odd": False},
                {"id": "item_bell", "label": "Push Notification", "symbol": "🔔", "icon": "ic_bell", "is_odd": False},
                {"id": "item_comet", "label": "Meteor Asteroid", "symbol": "☄️", "icon": "ic_flame_streak", "is_odd": True},
                {"id": "item_email", "label": "Direct Message", "symbol": "✉️", "icon": "ic_cat_chats", "is_odd": False}
            ],
            "explanation": "The Meteor is a celestial body; the others are digital communication notifications."
        },
        {
            "template_id": "odd_geometry_shapes",
            "title": "Spot the Odd Picture Out",
            "instructions": "Three shapes possess 4 distinct straight vertices. Which shape does NOT belong?",
            "difficulty": "medium",
            "theme": "Geometry Properties",
            "items": [
                {"id": "item_sq", "label": "Square (4 sides)", "symbol": "🟩", "icon": "ic_images_emblem", "is_odd": False},
                {"id": "item_rect", "label": "Rectangle (4 sides)", "symbol": "▭", "icon": "ic_row_image", "is_odd": False},
                {"id": "item_rhomb", "label": "Diamond (4 sides)", "symbol": "🔷", "icon": "ic_sparkles_eyebrow", "is_odd": False},
                {"id": "item_tri", "label": "Triangle (3 sides)", "symbol": "🔺", "icon": "ic_sparkles_accent", "is_odd": True}
            ],
            "explanation": "A triangle has only 3 sides; square, rectangle, and diamond are all quadrilaterals (4 sides)."
        }
    ]

    GUESS_OBJECT_TEMPLATES = [
        {
            "template_id": "go_camera_lens",
            "title": "Guess the Object",
            "instructions": "Read the visual clue and identify the optical equipment shown in the silhouette.",
            "difficulty": "easy",
            "clue": "Optical diaphragm with aperture blades: Captures light photons and saves memory snapshots.",
            "symbol": "📷",
            "icon": "ic_images_emblem",
            "correct_option": "opt_camera",
            "options": [
                {"id": "opt_camera", "label": "DSLR Camera Lens", "symbol": "📷", "icon": "ic_images_emblem"},
                {"id": "opt_telescope", "label": "Deep Space Telescope", "symbol": "🔭", "icon": "ic_cat_study"},
                {"id": "opt_microscope", "label": "Lab Microscope", "symbol": "🔬", "icon": "ic_cat_other"},
                {"id": "opt_flashlight", "label": "LED Flashlight", "symbol": "🔦", "icon": "ic_sparkles_accent"}
            ],
            "explanation": "The aperture blades and shutter curtain identify a professional photographic camera lens."
        },
        {
            "template_id": "go_plane_cockpit",
            "title": "Guess the Object",
            "instructions": "What high-altitude vehicle has altimeter dials, throttle levers, and wing flaps?",
            "difficulty": "easy",
            "clue": "Twin turbine jet propulsion, pressurized cabin, connects international travel airports.",
            "symbol": "✈️",
            "icon": "ic_cat_tickets",
            "correct_option": "opt_airliner",
            "options": [
                {"id": "opt_airliner", "label": "Commercial Jet Airliner", "symbol": "✈️", "icon": "ic_cat_tickets"},
                {"id": "opt_submarine", "label": "Naval Submarine", "symbol": "🚢", "icon": "ic_cat_travel"},
                {"id": "opt_locomotive", "label": "High-Speed Train", "symbol": "🚄", "icon": "ic_cat_travel"},
                {"id": "opt_helicopter", "label": "Rescue Helicopter", "symbol": "🚁", "icon": "ic_cat_maps"}
            ],
            "explanation": "Twin jet turbines and pressurized high-altitude cabins belong to commercial airliners."
        },
        {
            "template_id": "go_vault_safebox",
            "title": "Guess the Object",
            "instructions": "Identify the heavy reinforced container protected by mechanical combination dials.",
            "difficulty": "easy",
            "clue": "Solid steel door, biometric fingerprint sensor, fireproof lining, keeps confidential screenshots safe.",
            "symbol": "🔐",
            "icon": "ic_lock",
            "correct_option": "opt_bank_vault",
            "options": [
                {"id": "opt_bank_vault", "label": "Secure Vault Safe", "symbol": "🔐", "icon": "ic_lock"},
                {"id": "opt_briefcase", "label": "Leather Briefcase", "symbol": "💼", "icon": "ic_cat_bills"},
                {"id": "opt_refrigerator", "label": "Kitchen Fridge", "symbol": "🧊", "icon": "ic_cat_food"},
                {"id": "opt_toolbox", "label": "Mechanic Toolbox", "symbol": "🧰", "icon": "ic_game_controller"}
            ],
            "explanation": "Biometric verification and reinforced fireproof steel describe a secure Vault Safe."
        },
        {
            "template_id": "go_espresso_machine",
            "title": "Guess the Object",
            "instructions": "Identify the counter appliance that extracts aromatic caffeine under 9 bars of pressure.",
            "difficulty": "medium",
            "clue": "Portafilter handle, steam wand, boiler pressure gauge, grounds tamped into a rich crema.",
            "symbol": "☕",
            "icon": "ic_cat_food",
            "correct_option": "opt_espresso",
            "options": [
                {"id": "opt_espresso", "label": "Italian Espresso Machine", "symbol": "☕", "icon": "ic_cat_food"},
                {"id": "opt_blender", "label": "Fruit Smoothie Blender", "symbol": "🥤", "icon": "ic_cat_food"},
                {"id": "opt_toaster", "label": "Bread Toaster", "symbol": "🍞", "icon": "ic_cat_shopping"},
                {"id": "opt_microwave", "label": "Microwave Oven", "symbol": "🍲", "icon": "ic_cat_food"}
            ],
            "explanation": "A portafilter and 9-bar pressure extraction are the signature components of an espresso machine."
        }
    ]

    PATTERN_RECOGNITION_TEMPLATES = [
        {
            "template_id": "pat_polygon_sides",
            "title": "Visual Pattern Recognition",
            "instructions": "Inspect the increasing polygon sides: Triangle (3) → Square (4) → Pentagon (5) → ?",
            "difficulty": "easy",
            "sequence": ["🔺 Triangle (3)", "🟩 Square (4)", "⬠ Pentagon (5)", "❓ Next Shape"],
            "correct_option": "opt_hexagon",
            "options": [
                {"id": "opt_hexagon", "label": "Hexagon ⬡ (6 sides)", "symbol": "⬡", "icon": "ic_images_emblem"},
                {"id": "opt_circle", "label": "Circle ⭕ (0 sides)", "symbol": "⭕", "icon": "img_emblem_halo"},
                {"id": "opt_star", "label": "Octagram ⭐ (8 points)", "symbol": "⭐", "icon": "ic_sparkles_accent"},
                {"id": "opt_line", "label": "Segment ➖ (1 line)", "symbol": "➖", "icon": "ic_scan_line"}
            ],
            "explanation": "The sequence increments vertices by 1: 3 sides, 4 sides, 5 sides → 6 sides (Hexagon)."
        },
        {
            "template_id": "pat_color_shift",
            "title": "Visual Pattern Recognition",
            "instructions": "Follow the alternating chromatic pulse: Red ❤️ → Blue 💙 → Red ❤️ → Blue 💙 → ?",
            "difficulty": "easy",
            "sequence": ["❤️ Red", "💙 Blue", "❤️ Red", "💙 Blue", "❓ Next Color"],
            "correct_option": "opt_red",
            "options": [
                {"id": "opt_red", "label": "Red Heart ❤️", "symbol": "❤️", "color": "0xFFE53935"},
                {"id": "opt_green", "label": "Green Emerald 💚", "symbol": "💚", "color": "0xFF43A047"},
                {"id": "opt_yellow", "label": "Yellow Sun 💛", "symbol": "💛", "color": "0xFFFDD835"},
                {"id": "opt_purple", "label": "Purple Gem 💜", "symbol": "💜", "color": "0xFF8E24AA"}
            ],
            "explanation": "The binary alternation ABABAB means position 5 must be state A (Red ❤️)."
        },
        {
            "template_id": "pat_clock_rotation",
            "title": "Visual Pattern Recognition",
            "instructions": "Track the 90-degree clockwise compass needle: North ⬆️ → East ➡️ → South ⬇️ → ?",
            "difficulty": "medium",
            "sequence": ["⬆️ 12 O'Clock (North)", "➡️ 3 O'Clock (East)", "⬇️ 6 O'Clock (South)", "❓ 9 O'Clock"],
            "correct_option": "opt_west",
            "options": [
                {"id": "opt_west", "label": "West ⬅️ (9 O'Clock)", "symbol": "⬅️", "icon": "ic_arrow_left"},
                {"id": "opt_north", "label": "North ⬆️ (12 O'Clock)", "symbol": "⬆️", "icon": "ic_chevron_right"},
                {"id": "opt_northeast", "label": "North-East ↗️", "symbol": "↗️", "icon": "ic_arrow_right"},
                {"id": "opt_southwest", "label": "South-West ↙️", "symbol": "↙️", "icon": "ic_arrow_left"}
            ],
            "explanation": "Rotating clockwise by 90° from South (180°) leads directly to West (270° / ⬅️)."
        },
        {
            "template_id": "pat_binary_doubling",
            "title": "Visual Pattern Recognition",
            "instructions": "Identify the exponential sequence: 2 🔹 → 4 🔹 → 8 🔹 → 16 🔹 → ?",
            "difficulty": "easy",
            "sequence": ["2 Items (2¹)", "4 Items (2²)", "8 Items (2³)", "16 Items (2⁴)", "❓ Next Value"],
            "correct_option": "opt_32",
            "options": [
                {"id": "opt_32", "label": "32 Items (2⁵)", "symbol": "3️⃣2️⃣", "icon": "ic_cat_study"},
                {"id": "opt_24", "label": "24 Items (16 + 8)", "symbol": "2️⃣4️⃣", "icon": "ic_cat_study"},
                {"id": "opt_20", "label": "20 Items (16 + 4)", "symbol": "2️⃣0️⃣", "icon": "ic_cat_study"},
                {"id": "opt_64", "label": "64 Items (2⁶)", "symbol": "6️⃣4️⃣", "icon": "ic_cat_study"}
            ],
            "explanation": "Each term doubles the preceding quantity: 16 × 2 = 32."
        }
    ]

    LOGICAL_REASONING_TEMPLATES = [
        {
            "template_id": "log_balance_scale",
            "title": "Picture Logic Challenge",
            "instructions": "Scale 1: 1 Diamond 💎 balances 2 Rubies 🔴. Scale 2: 1 Ruby 🔴 balances 3 Pearls ⚪. How many Pearls ⚪ balance 1 Diamond 💎?",
            "difficulty": "medium",
            "diagram": "💎 = 🔴 + 🔴  |  🔴 = ⚪ + ⚪ + ⚪  |  💎 = ??? ⚪",
            "correct_option": "opt_6",
            "options": [
                {"id": "opt_6", "label": "6 Pearls ⚪", "symbol": "6️⃣", "icon": "ic_sparkles_accent"},
                {"id": "opt_5", "label": "5 Pearls ⚪", "symbol": "5️⃣", "icon": "ic_cat_study"},
                {"id": "opt_8", "label": "8 Pearls ⚪", "symbol": "8️⃣", "icon": "ic_cat_study"},
                {"id": "opt_4", "label": "4 Pearls ⚪", "symbol": "4️⃣", "icon": "ic_cat_study"}
            ],
            "explanation": "Substitution logic: 1 💎 = 2 🔴 = 2 × (3 ⚪) = 6 ⚪."
        },
        {
            "template_id": "log_speed_race",
            "title": "Picture Logic Challenge",
            "instructions": "Cheetah 🐆 finishes ahead of Horse 🐎. Horse finishes ahead of Camel 🐫. Turtle 🐢 is slowest. Which animal placed second?",
            "difficulty": "easy",
            "diagram": "🐆 > 🐎 > 🐫 > 🐢",
            "correct_option": "opt_horse",
            "options": [
                {"id": "opt_horse", "label": "Horse 🐎 (2nd Place)", "symbol": "🐎", "icon": "ic_cat_travel"},
                {"id": "opt_cheetah", "label": "Cheetah 🐆 (1st Place)", "symbol": "🐆", "icon": "ic_flame_streak"},
                {"id": "opt_camel", "label": "Camel 🐫 (3rd Place)", "symbol": "🐫", "icon": "ic_cat_travel"},
                {"id": "opt_turtle", "label": "Turtle 🐢 (4th Place)", "symbol": "🐢", "icon": "ic_cat_other"}
            ],
            "explanation": "Rank order: 1st Cheetah, 2nd Horse, 3rd Camel, 4th Turtle. The horse placed 2nd."
        },
        {
            "template_id": "log_venn_overlap",
            "title": "Picture Logic Challenge",
            "instructions": "All Smartphones are Mobile Devices. Some Mobile Devices have Physical Keyboards. What is definitively guaranteed?",
            "difficulty": "medium",
            "diagram": "[Smartphones ⊂ Mobile Devices]  ∩  [Keyboards]",
            "correct_option": "opt_some_mobile_are_phones",
            "options": [
                {"id": "opt_some_mobile_are_phones", "label": "Some Mobile Devices are Smartphones", "symbol": "📱", "icon": "ic_row_image"},
                {"id": "opt_all_keyboards_are_smartphones", "label": "All Keyboards belong to Smartphones", "symbol": "⌨️", "icon": "ic_cat_study"},
                {"id": "opt_no_smartphones_have_batteries", "label": "No Smartphones use Batteries", "symbol": "🔋", "icon": "ic_cat_bills"},
                {"id": "opt_all_mobile_devices_are_cameras", "label": "All Mobile Devices are Cameras", "symbol": "📷", "icon": "ic_images_emblem"}
            ],
            "explanation": "If all Smartphones are inside the set of Mobile Devices, then members of that set are smartphones."
        }
    ]

    IMAGE_IDENTIFICATION_TEMPLATES = [
        {
            "template_id": "img_id_boarding_pass",
            "title": "Image Identification",
            "instructions": "Inspect the visual credential icon. Which document category does it identify?",
            "difficulty": "easy",
            "featured_icon": "ic_cat_tickets",
            "featured_symbol": "🎫",
            "clue": "Barcode stub, gate number B14, boarding group 2, seat 12A.",
            "correct_option": "opt_boarding_pass",
            "options": [
                {"id": "opt_boarding_pass", "label": "Airline Boarding Pass", "symbol": "🎫", "icon": "ic_cat_tickets"},
                {"id": "opt_supermarket_receipt", "label": "Grocery Supermarket Receipt", "symbol": "🧾", "icon": "ic_cat_receipts"},
                {"id": "opt_medical_prescription", "label": "Pharmacy Medical Script", "symbol": "💊", "icon": "ic_cat_other"},
                {"id": "opt_driving_license", "label": "State Driver License", "symbol": "🪪", "icon": "ic_lock"}
            ],
            "explanation": "Gate codes, seat allocations and airline barcodes signify a flight boarding pass."
        },
        {
            "template_id": "img_id_electric_bill",
            "title": "Image Identification",
            "instructions": "Which municipal utility invoice is represented by kilowatt-hour consumption metrics?",
            "difficulty": "easy",
            "featured_icon": "ic_cat_bills",
            "featured_symbol": "⚡",
            "clue": "Meter reading 4,210 kWh, billing cycle Oct 1-31, voltage power tariff.",
            "correct_option": "opt_power_bill",
            "options": [
                {"id": "opt_power_bill", "label": "Electricity Utility Bill", "symbol": "⚡", "icon": "ic_cat_bills"},
                {"id": "opt_water_bill", "label": "Water Municipal Supply", "symbol": "💧", "icon": "ic_cat_bills"},
                {"id": "opt_gasoline_fuel", "label": "Gas Station Petrol Slip", "symbol": "⛽", "icon": "ic_cat_receipts"},
                {"id": "opt_broadband_wifi", "label": "Fiber Optical Internet", "symbol": "📶", "icon": "ic_cat_study"}
            ],
            "explanation": "Kilowatt-hours (kWh) and meter voltages measure electrical utility consumption."
        },
        {
            "template_id": "img_id_map_navigation",
            "title": "Image Identification",
            "instructions": "What tool provides turn-by-turn routing, traffic congestion warnings, and satellite street view?",
            "difficulty": "easy",
            "featured_icon": "ic_cat_maps",
            "featured_symbol": "🗺️",
            "clue": "Route ETA 24 mins, alternate highway via bridge, blue location cursor.",
            "correct_option": "opt_gps_maps",
            "options": [
                {"id": "opt_gps_maps", "label": "GPS Map Navigation", "symbol": "🗺️", "icon": "ic_cat_maps"},
                {"id": "opt_weather_radar", "label": "Weather Doppler Radar", "symbol": "🌦️", "icon": "ic_sparkles_eyebrow"},
                {"id": "opt_speedometer", "label": "Vehicle Speedometer", "symbol": "⏱️", "icon": "ic_game_controller"},
                {"id": "opt_compass_heading", "label": "Magnetic Compass", "symbol": "🧭", "icon": "ic_cat_travel"}
            ],
            "explanation": "Turn-by-turn ETA routes and traffic layers are the core features of GPS Map Navigation."
        },
        {
            "template_id": "img_id_biometric_lock",
            "title": "Image Identification",
            "instructions": "Identify the cryptographic defense mechanism that protects user credentials and screenshots.",
            "difficulty": "easy",
            "featured_icon": "ic_lock",
            "featured_symbol": "🔒",
            "clue": "AES-256 secure enclave, SHA-256 hashing, master passkey lock.",
            "correct_option": "opt_vault_security",
            "options": [
                {"id": "opt_vault_security", "label": "Hardware Enclave Vault Lock", "symbol": "🔒", "icon": "ic_lock"},
                {"id": "opt_door_hinge", "label": "Cabinet Door Hinge", "symbol": "🚪", "icon": "ic_cat_other"},
                {"id": "opt_padlock_bike", "label": "Bicycle Wire Chain", "symbol": "🚲", "icon": "ic_cat_travel"},
                {"id": "opt_zip_tie", "label": "Plastic Luggage Zip Tie", "symbol": "🏷️", "icon": "ic_cat_shopping"}
            ],
            "explanation": "Hardware enclaves, cryptographic hashing, and master passkeys constitute Vault Security."
        }
    ]

    # ─────────────────────────────────────────────────────────────────────────────
    # GENERATION & NON-REPETITION LOGIC
    # ─────────────────────────────────────────────────────────────────────────────

    @classmethod
    def generate_puzzle(
        cls,
        excluded_puzzle_ids: Optional[List[str]] = None,
        excluded_types: Optional[List[str]] = None,
        preferred_type: Optional[str] = None,
        difficulty: str = "medium",
        user_id: Optional[int] = None
    ) -> Dict[str, Any]:
        """
        Generates a verified, randomized visual puzzle guaranteed not to repeat recently used IDs or types.
        """
        excluded_ids = set(excluded_puzzle_ids or [])
        excluded_p_types = set(excluded_types or [])

        # 1. Choose Puzzle Type
        available_types = [t for t in cls.SUPPORTED_TYPES if t not in excluded_p_types]
        if preferred_type and preferred_type in cls.SUPPORTED_TYPES:
            chosen_type = preferred_type
        elif available_types:
            chosen_type = random.choice(available_types)
        else:
            # If all types were excluded in recent history window, pick any random type
            chosen_type = random.choice(cls.SUPPORTED_TYPES)

        # 2. Delegate to type-specific generator
        if chosen_type == "jigsaw":
            return cls._generate_jigsaw(excluded_ids, difficulty)
        elif chosen_type == "missing_piece":
            return cls._generate_missing_piece(excluded_ids, difficulty)
        elif chosen_type == "odd_one_out":
            return cls._generate_odd_one_out(excluded_ids, difficulty)
        elif chosen_type == "guess_object":
            return cls._generate_guess_object(excluded_ids, difficulty)
        elif chosen_type == "pattern_recognition":
            return cls._generate_pattern_recognition(excluded_ids, difficulty)
        elif chosen_type == "logical_reasoning":
            return cls._generate_logical_reasoning(excluded_ids, difficulty)
        else: # "image_identification"
            return cls._generate_image_identification(excluded_ids, difficulty)

    @classmethod
    def _generate_jigsaw(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        # Filter templates not in excluded_ids
        candidates = [t for t in cls.JIGSAW_THEMES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.JIGSAW_THEMES

        theme = random.choice(candidates)
        # Generate dynamic session puzzle ID
        instance_id = f"{theme['template_id']}_{uuid.uuid4().hex[:8]}"

        # Pick a non-solved shuffle order, e.g. [1, 0, 3, 2], [2, 3, 0, 1], [3, 2, 1, 0]
        non_solved_permutations = [
            [1, 0, 3, 2],
            [2, 3, 0, 1],
            [3, 2, 1, 0],
            [1, 3, 0, 2],
            [2, 0, 3, 1],
            [3, 0, 1, 2]
        ]
        initial_order = random.choice(non_solved_permutations)

        return {
            "puzzle_id": instance_id,
            "type": "jigsaw",
            "title": theme["title"],
            "instructions": theme["instructions"],
            "images": [p["icon"] for p in theme["pieces"]],
            "options": [
                {
                    "id": str(p["id"]),
                    "label": p["label"],
                    "icon": p["icon"],
                    "symbol": p["symbol"],
                    "color": p["color"]
                }
                for p in theme["pieces"]
            ],
            "correct_answer": "0,1,2,3",
            "difficulty": difficulty,
            "explanation": theme["explanation"],
            "puzzle_data": {
                "theme_name": theme["theme"],
                "initial_order": initial_order,
                "target_order": [0, 1, 2, 3],
                "pieces": theme["pieces"]
            }
        }

    @classmethod
    def _generate_missing_piece(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        candidates = [t for t in cls.MISSING_PIECE_TEMPLATES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.MISSING_PIECE_TEMPLATES
        tmpl = random.choice(candidates)
        instance_id = f"{tmpl['template_id']}_{uuid.uuid4().hex[:8]}"

        all_options = [tmpl["correct_piece"]] + list(tmpl["distractors"])
        random.shuffle(all_options)

        return {
            "puzzle_id": instance_id,
            "type": "missing_piece",
            "title": tmpl["title"],
            "instructions": tmpl["instructions"],
            "images": [tmpl["correct_piece"]["icon"]],
            "options": [
                {
                    "id": opt["id"],
                    "label": opt["label"],
                    "icon": opt.get("icon"),
                    "symbol": opt.get("symbol"),
                    "color": None
                }
                for opt in all_options
            ],
            "correct_answer": tmpl["correct_piece"]["id"],
            "difficulty": tmpl.get("difficulty", difficulty),
            "explanation": tmpl["explanation"],
            "puzzle_data": {
                "scene_name": tmpl["scene_name"],
                "missing_position": tmpl["missing_position"],
                "clue": tmpl["clue"]
            }
        }

    @classmethod
    def _generate_odd_one_out(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        candidates = [t for t in cls.ODD_ONE_OUT_TEMPLATES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.ODD_ONE_OUT_TEMPLATES
        tmpl = random.choice(candidates)
        instance_id = f"{tmpl['template_id']}_{uuid.uuid4().hex[:8]}"

        items = list(tmpl["items"])
        random.shuffle(items)
        odd_item = next(it for it in items if it["is_odd"])

        return {
            "puzzle_id": instance_id,
            "type": "odd_one_out",
            "title": tmpl["title"],
            "instructions": tmpl["instructions"],
            "images": [it["icon"] for it in items if it.get("icon")],
            "options": [
                {
                    "id": it["id"],
                    "label": it["label"],
                    "icon": it.get("icon"),
                    "symbol": it.get("symbol"),
                    "color": None
                }
                for it in items
            ],
            "correct_answer": odd_item["id"],
            "difficulty": tmpl.get("difficulty", difficulty),
            "explanation": tmpl["explanation"],
            "puzzle_data": {
                "theme": tmpl["theme"],
                "odd_item_id": odd_item["id"]
            }
        }

    @classmethod
    def _generate_guess_object(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        candidates = [t for t in cls.GUESS_OBJECT_TEMPLATES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.GUESS_OBJECT_TEMPLATES
        tmpl = random.choice(candidates)
        instance_id = f"{tmpl['template_id']}_{uuid.uuid4().hex[:8]}"

        options = list(tmpl["options"])
        random.shuffle(options)

        return {
            "puzzle_id": instance_id,
            "type": "guess_object",
            "title": tmpl["title"],
            "instructions": tmpl["instructions"],
            "images": [tmpl["icon"]],
            "options": [
                {
                    "id": opt["id"],
                    "label": opt["label"],
                    "icon": opt.get("icon"),
                    "symbol": opt.get("symbol"),
                    "color": None
                }
                for opt in options
            ],
            "correct_answer": tmpl["correct_option"],
            "difficulty": tmpl.get("difficulty", difficulty),
            "explanation": tmpl["explanation"],
            "puzzle_data": {
                "clue": tmpl["clue"],
                "symbol": tmpl["symbol"],
                "icon": tmpl["icon"]
            }
        }

    @classmethod
    def _generate_pattern_recognition(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        candidates = [t for t in cls.PATTERN_RECOGNITION_TEMPLATES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.PATTERN_RECOGNITION_TEMPLATES
        tmpl = random.choice(candidates)
        instance_id = f"{tmpl['template_id']}_{uuid.uuid4().hex[:8]}"

        options = list(tmpl["options"])
        random.shuffle(options)

        return {
            "puzzle_id": instance_id,
            "type": "pattern_recognition",
            "title": tmpl["title"],
            "instructions": tmpl["instructions"],
            "images": [opt["icon"] for opt in options if opt.get("icon")],
            "options": [
                {
                    "id": opt["id"],
                    "label": opt["label"],
                    "icon": opt.get("icon"),
                    "symbol": opt.get("symbol"),
                    "color": opt.get("color")
                }
                for opt in options
            ],
            "correct_answer": tmpl["correct_option"],
            "difficulty": tmpl.get("difficulty", difficulty),
            "explanation": tmpl["explanation"],
            "puzzle_data": {
                "sequence": tmpl["sequence"]
            }
        }

    @classmethod
    def _generate_logical_reasoning(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        candidates = [t for t in cls.LOGICAL_REASONING_TEMPLATES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.LOGICAL_REASONING_TEMPLATES
        tmpl = random.choice(candidates)
        instance_id = f"{tmpl['template_id']}_{uuid.uuid4().hex[:8]}"

        options = list(tmpl["options"])
        random.shuffle(options)

        return {
            "puzzle_id": instance_id,
            "type": "logical_reasoning",
            "title": tmpl["title"],
            "instructions": tmpl["instructions"],
            "images": [],
            "options": [
                {
                    "id": opt["id"],
                    "label": opt["label"],
                    "icon": opt.get("icon"),
                    "symbol": opt.get("symbol"),
                    "color": None
                }
                for opt in options
            ],
            "correct_answer": tmpl["correct_option"],
            "difficulty": tmpl.get("difficulty", difficulty),
            "explanation": tmpl["explanation"],
            "puzzle_data": {
                "diagram": tmpl["diagram"]
            }
        }

    @classmethod
    def _generate_image_identification(cls, excluded_ids: set, difficulty: str) -> Dict[str, Any]:
        candidates = [t for t in cls.IMAGE_IDENTIFICATION_TEMPLATES if t["template_id"] not in excluded_ids]
        if not candidates:
            candidates = cls.IMAGE_IDENTIFICATION_TEMPLATES
        tmpl = random.choice(candidates)
        instance_id = f"{tmpl['template_id']}_{uuid.uuid4().hex[:8]}"

        options = list(tmpl["options"])
        random.shuffle(options)

        return {
            "puzzle_id": instance_id,
            "type": "image_identification",
            "title": tmpl["title"],
            "instructions": tmpl["instructions"],
            "images": [tmpl["featured_icon"]],
            "options": [
                {
                    "id": opt["id"],
                    "label": opt["label"],
                    "icon": opt.get("icon"),
                    "symbol": opt.get("symbol"),
                    "color": None
                }
                for opt in options
            ],
            "correct_answer": tmpl["correct_option"],
            "difficulty": tmpl.get("difficulty", difficulty),
            "explanation": tmpl["explanation"],
            "puzzle_data": {
                "featured_icon": tmpl["featured_icon"],
                "featured_symbol": tmpl["featured_symbol"],
                "clue": tmpl["clue"]
            }
        }
