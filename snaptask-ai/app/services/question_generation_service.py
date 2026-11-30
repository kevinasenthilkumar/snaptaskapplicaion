"""
SnapTask AI Question Generation Service for Puzzle Challenge.
Supports multiple puzzle types, difficulties, validation, and dynamic generation
with verified fallbacks across all categories.
"""

import os
import random
from typing import List, Dict, Any, Optional

class QuestionGenerationService:
    """
    Service responsible for generating and serving validated puzzle questions.
    Decoupled from screenshot classification.
    """

    # Comprehensive question bank across all 6 categories and difficulties
    QUESTION_BANK: List[Dict[str, Any]] = [
        # ── 1. Picture Puzzles ────────────────────────────────────────────────
        {
            "id": "pic_01",
            "type": "picture_puzzles",
            "difficulty": "easy",
            "question": "Which shape completes the sequence: Circle ⭕ -> Triangle 🔺 -> Square 🟩 -> ?",
            "options": ["Pentagon ⬠", "Circle ⭕", "Straight Line ➖", "Dot ⚫"],
            "correct_answer": "Pentagon ⬠",
            "explanation": "Each shape increases its number of sides: 0/1 curve -> 3 sides -> 4 sides -> 5 sides (Pentagon).",
            "visual_hint": "⭕ (0) → 🔺 (3) → 🟩 (4) → ?"
        },
        {
            "id": "pic_02",
            "type": "picture_puzzles",
            "difficulty": "medium",
            "question": "Which of these icons is the ODD one out based on geometric symmetry?",
            "options": ["Circle ⭕", "Square 🟩", "Equilateral Triangle 🔺", "Scalene Triangle 📐"],
            "correct_answer": "Scalene Triangle 📐",
            "explanation": "A circle, square, and equilateral triangle all possess multiple reflectional symmetries, whereas a scalene triangle has no symmetry lines.",
            "visual_hint": "⭕ | 🟩 | 🔺 | 📐"
        },
        {
            "id": "pic_03",
            "type": "picture_puzzles",
            "difficulty": "medium",
            "question": "In a 3x3 visual grid, Row 1 has [1, 2, 3 dots], Row 2 has [2, 4, 6 dots]. How many dots belong in Row 3: [3, 6, ?]?",
            "options": ["7", "8", "9", "12"],
            "correct_answer": "9",
            "explanation": "Row 1 is multiples of 1 (1, 2, 3). Row 2 is multiples of 2 (2, 4, 6). Row 3 is multiples of 3 (3, 6, 9).",
            "visual_hint": "[●] [●●] [●●●]\n[●●] [●●●●] [●●●●●●]\n[●●●] [●●●●●●] [ ? ]"
        },
        {
            "id": "pic_04",
            "type": "picture_puzzles",
            "difficulty": "hard",
            "question": "A clock face shows 3:15. What is the acute angle between the hour hand and minute hand?",
            "options": ["0°", "7.5°", "15°", "22.5°"],
            "correct_answer": "7.5°",
            "explanation": "At 3:15, the minute hand is exactly on 3 (90°). The hour hand has moved 15/60 = 1/4 of the way between 3 and 4 (30° / 4 = 7.5°).",
            "visual_hint": "Clock Face: 🕒 (3:15 PM)"
        },
        {
            "id": "pic_05",
            "type": "picture_puzzles",
            "difficulty": "easy",
            "question": "Look at the pattern: ⬆️ (Up) -> ➡️ (Right) -> ⬇️ (Down) -> ?",
            "options": ["⬅️ (Left)", "⬆️ (Up)", "↗️ (Up-Right)", "🔄 (Circle)"],
            "correct_answer": "⬅️ (Left)",
            "explanation": "The arrow rotates 90 degrees clockwise at each step.",
            "visual_hint": "⬆️ → ➡️ → ⬇️ → ?"
        },

        # ── 2. General Knowledge ──────────────────────────────────────────────
        {
            "id": "gk_01",
            "type": "general_knowledge",
            "difficulty": "easy",
            "question": "Which planet in our solar system is known as the Red Planet?",
            "options": ["Venus", "Mars", "Jupiter", "Saturn"],
            "correct_answer": "Mars",
            "explanation": "Mars appears red because of the widespread iron oxide (rust) on its surface.",
        },
        {
            "id": "gk_02",
            "type": "general_knowledge",
            "difficulty": "easy",
            "question": "What is the primary gas found in Earth's atmosphere?",
            "options": ["Oxygen", "Carbon Dioxide", "Nitrogen", "Hydrogen"],
            "correct_answer": "Nitrogen",
            "explanation": "Nitrogen makes up approximately 78% of Earth's atmosphere, followed by oxygen at roughly 21%.",
        },
        {
            "id": "gk_03",
            "type": "general_knowledge",
            "difficulty": "medium",
            "question": "Who is credited with inventing the World Wide Web in 1989?",
            "options": ["Alan Turing", "Tim Berners-Lee", "Vint Cerf", "Steve Jobs"],
            "correct_answer": "Tim Berners-Lee",
            "explanation": "Sir Tim Berners-Lee invented the World Wide Web while working at CERN in 1989.",
        },
        {
            "id": "gk_04",
            "type": "general_knowledge",
            "difficulty": "medium",
            "question": "Which element has the chemical symbol 'Au' on the periodic table?",
            "options": ["Silver", "Gold", "Copper", "Platinum"],
            "correct_answer": "Gold",
            "explanation": "The symbol Au comes from the Latin word 'aurum', meaning shining dawn or gold.",
        },
        {
            "id": "gk_05",
            "type": "general_knowledge",
            "difficulty": "hard",
            "question": "What is the time complexity of searching for an element in a balanced Binary Search Tree (AVL tree)?",
            "options": ["O(1)", "O(n)", "O(log n)", "O(n log n)"],
            "correct_answer": "O(log n)",
            "explanation": "Because an AVL tree guarantees a height of O(log n), search operations always take O(log n) time.",
        },

        # ── 3. Logical Reasoning ──────────────────────────────────────────────
        {
            "id": "lr_01",
            "type": "logical_reasoning",
            "difficulty": "easy",
            "question": "What number comes next in this sequence: 2, 4, 8, 16, ?",
            "options": ["20", "24", "32", "36"],
            "correct_answer": "32",
            "explanation": "Each number is multiplied by 2 (powers of 2: 2^1, 2^2, 2^3, 2^4, 2^5 = 32).",
        },
        {
            "id": "lr_02",
            "type": "logical_reasoning",
            "difficulty": "medium",
            "question": "All roses are flowers. Some flowers fade quickly. Which of the following conclusions is CERTAINLY true?",
            "options": [
                "All roses fade quickly",
                "Some flowers are roses",
                "No roses fade quickly",
                "All flowers are roses"
            ],
            "correct_answer": "Some flowers are roses",
            "explanation": "Since all roses belong to the set of flowers, any member of the roses set is a flower; therefore, some flowers are roses.",
        },
        {
            "id": "lr_03",
            "type": "logical_reasoning",
            "difficulty": "medium",
            "question": "If 'SNAP' is coded as 'TOBQ', what is 'TASK' coded as?",
            "options": ["UBTL", "UARL", "TCUL", "SBTL"],
            "correct_answer": "UBTL",
            "explanation": "Each letter is shifted forward by +1 in the alphabet: T->U, A->B, S->T, K->L.",
        },
        {
            "id": "lr_04",
            "type": "logical_reasoning",
            "difficulty": "hard",
            "question": "Pointing to a photograph, a woman says: 'He is the only son of my father's only daughter.' Who is the man in the photo to the woman?",
            "options": ["Her Brother", "Her Son", "Her Husband", "Her Nephew"],
            "correct_answer": "Her Son",
            "explanation": "The woman's father's only daughter is the woman herself. Her only son is her son.",
        },
        {
            "id": "lr_05",
            "type": "logical_reasoning",
            "difficulty": "easy",
            "question": "Which number replaces the question mark: 5, 10, 15, 20, ?",
            "options": ["22", "25", "30", "35"],
            "correct_answer": "25",
            "explanation": "The arithmetic progression adds +5 at each step.",
        },

        # ── 4. Riddles ────────────────────────────────────────────────────────
        {
            "id": "rid_01",
            "type": "riddles",
            "difficulty": "easy",
            "question": "What has keys but can't open locks, and has space but no room?",
            "options": ["A Map", "A Keyboard", "A Treasure Chest", "A Piano"],
            "correct_answer": "A Keyboard",
            "explanation": "A computer keyboard has keys (letters/numbers) and a space bar, but cannot open physical locks.",
        },
        {
            "id": "rid_02",
            "type": "riddles",
            "difficulty": "medium",
            "question": "I speak without a mouth and hear without ears. I have no body, but I come alive with wind. What am I?",
            "options": ["An Echo", "A Shadow", "A Cloud", "A Whisper"],
            "correct_answer": "An Echo",
            "explanation": "An echo returns sound waves without a physical body or mouth.",
        },
        {
            "id": "rid_03",
            "type": "riddles",
            "difficulty": "easy",
            "question": "What gets wetter and wetter the more it dries?",
            "options": ["A Sponge", "A Towel", "Water", "A Cloud"],
            "correct_answer": "A Towel",
            "explanation": "As a towel dries your hands or body, it absorbs moisture and becomes wetter.",
        },
        {
            "id": "rid_04",
            "type": "riddles",
            "difficulty": "hard",
            "question": "The person who makes it has no need of it; the person who buys it has no use for it. The person who uses it can neither see nor feel it. What is it?",
            "options": ["A Coffin", "A Poison", "A Secret", "A Mirror"],
            "correct_answer": "A Coffin",
            "explanation": "A coffin is made by a carpenter, bought by a grieving family, and used by the deceased.",
        },
        {
            "id": "rid_05",
            "type": "riddles",
            "difficulty": "medium",
            "question": "What can travel around the world while staying in a corner?",
            "options": ["A Compass", "A Postage Stamp", "An Airplane", "A Postcard"],
            "correct_answer": "A Postage Stamp",
            "explanation": "A postage stamp is affixed to the corner of an envelope and travels across the globe.",
        },

        # ── 5. Pattern Recognition ────────────────────────────────────────────
        {
            "id": "pat_01",
            "type": "pattern_recognition",
            "difficulty": "easy",
            "question": "Identify the next number in the Fibonacci sequence: 1, 1, 2, 3, 5, 8, ?",
            "options": ["11", "12", "13", "15"],
            "correct_answer": "13",
            "explanation": "In the Fibonacci sequence, each term is the sum of the previous two: 5 + 8 = 13.",
        },
        {
            "id": "pat_02",
            "type": "pattern_recognition",
            "difficulty": "medium",
            "question": "Find the missing letter in this pattern: A, C, F, J, ?",
            "options": ["M", "N", "O", "P"],
            "correct_answer": "O",
            "explanation": "The step size increments by +1: A (+2) -> C (+3) -> F (+4) -> J (+5) -> O.",
        },
        {
            "id": "pat_03",
            "type": "pattern_recognition",
            "difficulty": "medium",
            "question": "What is the missing term: 3, 9, 27, 81, ?",
            "options": ["162", "214", "243", "289"],
            "correct_answer": "243",
            "explanation": "Geometric progression multiplied by 3 at each step: 81 * 3 = 243.",
        },
        {
            "id": "pat_04",
            "type": "pattern_recognition",
            "difficulty": "hard",
            "question": "Find the next number: 2, 3, 5, 7, 11, 13, ?",
            "options": ["15", "17", "19", "21"],
            "correct_answer": "17",
            "explanation": "The sequence consists of prime numbers in ascending order. The prime after 13 is 17.",
        },
        {
            "id": "pat_05",
            "type": "pattern_recognition",
            "difficulty": "easy",
            "question": "Identify the missing value: 100, 90, 80, 70, ?",
            "options": ["50", "60", "65", "55"],
            "correct_answer": "60",
            "explanation": "Decreases by 10 at each step: 70 - 10 = 60.",
        },

        # ── 6. AI-Generated Questions ─────────────────────────────────────────
        {
            "id": "ai_01",
            "type": "ai_generated",
            "difficulty": "easy",
            "question": "Which AI learning paradigm learns from interactions through trial, reward, and punishment?",
            "options": ["Supervised Learning", "Reinforcement Learning", "Unsupervised Learning", "Static Heuristics"],
            "correct_answer": "Reinforcement Learning",
            "explanation": "Reinforcement learning optimizes an agent's policy based on scalar reward feedback from the environment.",
        },
        {
            "id": "ai_02",
            "type": "ai_generated",
            "difficulty": "medium",
            "question": "In natural language processing, what does 'TF-IDF' stand for?",
            "options": [
                "Term Frequency - Inverse Document Frequency",
                "Total Frequency - Index Data File",
                "Text Formatting - Integrated Data Framework",
                "Transform Filter - Internal Distribution Factor"
            ],
            "correct_answer": "Term Frequency - Inverse Document Frequency",
            "explanation": "TF-IDF evaluates how important a word is to a document in a collection or corpus.",
        },
        {
            "id": "ai_03",
            "type": "ai_generated",
            "difficulty": "medium",
            "question": "What is the purpose of the 'Attention mechanism' in modern Transformer neural networks?",
            "options": [
                "To reduce GPU cooling requirements",
                "To dynamically weight the relevance of different input tokens regardless of distance",
                "To compress images into JPEG format",
                "To encrypt API communication keys"
            ],
            "correct_answer": "To dynamically weight the relevance of different input tokens regardless of distance",
            "explanation": "Self-attention computes dynamic weights allowing tokens to capture context from any position in the sequence.",
        },
        {
            "id": "ai_04",
            "type": "ai_generated",
            "difficulty": "hard",
            "question": "Which of the following activation functions helps prevent the vanishing gradient problem in deep networks?",
            "options": ["Sigmoid", "ReLU (Rectified Linear Unit)", "Tanh", "Step Function"],
            "correct_answer": "ReLU (Rectified Linear Unit)",
            "explanation": "ReLU has a constant gradient of 1 for positive inputs, avoiding gradient saturation experienced with Sigmoid or Tanh.",
        },
        {
            "id": "ai_05",
            "type": "ai_generated",
            "difficulty": "easy",
            "question": "What is the process of converting continuous analog signals or continuous word tokens into numeric representations called?",
            "options": ["Embedding / Vectorization", "Defragmentation", "Overfitting", "Garbage Collection"],
            "correct_answer": "Embedding / Vectorization",
            "explanation": "Vector embeddings represent complex semantic features as continuous floating-point vectors.",
        },
    ]

    @classmethod
    def generate_questions(
        cls,
        puzzle_type: str = "general_knowledge",
        difficulty: str = "medium",
        count: int = 5,
        excluded_ids: Optional[List[str]] = None
    ) -> List[Dict[str, Any]]:
        """
        Generate a batch of validated questions for the Puzzle Challenge.
        Ensures valid single correct answer, proper options, and unique session questions.
        """
        excluded = set(excluded_ids or [])

        # Filter candidates matching type and difficulty (with fallback to any difficulty if needed)
        filtered = [
            q for q in cls.QUESTION_BANK
            if q["type"] == puzzle_type and q["id"] not in excluded
        ]

        # Prioritize matching difficulty
        matching_difficulty = [q for q in filtered if q.get("difficulty") == difficulty]
        other_difficulty = [q for q in filtered if q.get("difficulty") != difficulty]

        pool = matching_difficulty + other_difficulty

        # If pool still has fewer than requested, include from all types
        if len(pool) < count:
            remaining = [q for q in cls.QUESTION_BANK if q["id"] not in excluded and q not in pool]
            pool.extend(remaining)

        # Shuffle and select required count
        selected = pool[:count]
        if len(selected) < count:
            # If still short, recycle without immediate duplicates
            additional = [q for q in cls.QUESTION_BANK if q not in selected]
            selected.extend(additional[:count - len(selected)])

        # Validation guarantee: exactly 4 options, valid correct answer, explanation
        validated: List[Dict[str, Any]] = []
        for q in selected:
            options = list(q["options"])
            correct = q["correct_answer"]
            assert correct in options, f"Question {q['id']} has invalid correct_answer"
            assert len(options) == 4, f"Question {q['id']} does not have 4 options"
            
            # Shuffle options presentation order
            shuffled_options = list(options)
            random.shuffle(shuffled_options)

            validated.append({
                "id": q["id"],
                "question": q["question"],
                "options": shuffled_options,
                "correct_answer": correct,
                "explanation": q.get("explanation", "Correct answer."),
                "difficulty": q.get("difficulty", difficulty),
                "type": q.get("type", puzzle_type),
                "visual_hint": q.get("visual_hint"),
            })

        return validated
