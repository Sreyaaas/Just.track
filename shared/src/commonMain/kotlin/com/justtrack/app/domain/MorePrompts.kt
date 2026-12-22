package com.justtrack.app.domain

/** The rest of the prompts that come with the app. */
internal val morePrompts: List<PromptTemplate> = listOf(
    PromptTemplate("order", "What should I order?", "From a photo of the menu", PromptTopic.FOOD, """
        Here's a menu. Tell me what to order at this place: {Kind of food}

        I eat: {What I eat: anything|vegetarian|vegan|eggs are fine|no beef or pork}
        People: {How many people: 1|2|3|4 or more}
        Budget for all of us: {Budget?}
        I don't like: {What I don't like?}

        Give me one order that works together, with what each thing is in a few words and the total. Then one thing here most people miss, and one to skip. Only use what's on the menu. If you can't read a price, say so.
    """, photos = true, words = "menu restaurant order eat dish"),
    PromptTemplate("healthier", "Make this dish lighter", "Same taste, better for you", PromptTopic.FOOD, """
        Make this dish lighter without losing the taste: {Dish}

        I want: {I want: more protein|less oil|less sugar|fewer calories}
        I eat: {What I eat: anything|vegetarian|vegan|eggs are fine|no beef or pork}

        Tell me the two or three changes that matter most, what each one does to the taste, and the new recipe in short steps. Give a rough before and after for calories and protein in one serving, and say that it's an estimate.
    """, words = "healthy protein calories light fat gym"),
    PromptTemplate("pack", "What should I pack?", "For the place, weather and days", PromptTopic.TRAVEL, """
        Make my packing list for {Where}.

        When and how long: {When}
        Getting there by: {Travelling by: flight|train|bus|bike|car}
        What I'll do there: {What you'll do?}
        Bag: {Bag: backpack|cabin bag|suitcase}

        Group it into wear, carry, papers and last minute, with how many of each. Leave out the obvious. Point out what people forget for this place, what's cheaper to buy there, and anything I can't take that way. Say what weather you're assuming.
    """, words = "pack packing bag luggage"),
    PromptTemplate("route", "Best way to get there", "Time, cost and comfort", PromptTopic.TRAVEL, """
        What's the best way to go from {Starting from} to {Where to}?

        On: {When}
        I care most about: {I care about: cost|time|comfort}
        People: {How many people: 1|2|3|4 or more}

        Compare the real options, like train, bus, flight and driving, with door to door time and rough cost for all of us. Say which one you'd take and why, which side of the day to leave, and how early to book. Fares and timings change, so tell me what to check and where.
    """, words = "route train bus flight reach travel way"),
    PromptTemplate("compare", "Compare two things", "And say which one wins", PromptTopic.BUYING, """
        Compare these for me: {First one} and {Second one}

        I'd use it for: {What for}
        What matters to me: {What matters most?}

        Skip everything that's the same in both. Tell me the three differences I'd really notice in daily use, who each one is for, and which one you'd buy for my use. If they're close, say so and go for the cheaper one. Check today's prices in India if you can.
    """, words = "vs compare difference better between"),
    PromptTemplate("used", "Buying it second hand", "What to check, what to pay", PromptTopic.BUYING, """
        I want to buy this second hand: {What}

        Asking price: {Price}
        Age and condition: {Age and condition?}
        Seller: {Seller: a stranger online|a friend|a shop}

        Tell me what it should cost used in India, and the price to walk away at. List what to check in person in the order I should do it, with how to test each one in under a minute. Then the signs of a stolen, repaired or fake one, the papers to ask for, and one polite line to bring the price down.
    """, photos = true, words = "used second hand olx old refurbished"),
    PromptTemplate("reply", "Reply to this", "When you don't know what to say", PromptTopic.WRITING, """
        Help me reply to this message: {Their message}

        From: {Who's it from}
        I want to: {I want to: say yes|say no nicely|ask for time|calm things down|end the chat}
        Good to know: {Anything else?}

        First tell me in one line what they really want. Then give me three replies that sound like a normal person texting: short, warm and firm. Don't over-apologise and don't promise anything I didn't say.
    """, photos = true, words = "reply answer respond text whatsapp"),
    PromptTemplate("caption", "Caption for a photo", "That isn't cringe", PromptTopic.WRITING, """
        Write captions for this photo or post: {What's in it}

        For: {For: Instagram|WhatsApp status|LinkedIn}
        Mood: {Mood: funny|simple|a bit poetic|proud}
        Language: {Language?}

        Give me eight, all under twelve words, each different in style. No hashtags unless I ask, no rocket emojis, no quotes everyone has seen. Mark the one you'd post.
    """, photos = true, words = "caption instagram post photo status bio"),
    PromptTemplate("wish", "A wish or a short speech", "Birthday, wedding, farewell", PromptTopic.WRITING, """
        Write a {What: birthday wish|wedding wish|farewell speech|toast|thank you note} for {Who for}.

        How I know them: {How you know them}
        Something only we'd know: {A memory or habit?}
        Length: {Length: two lines|a paragraph|a one minute speech}

        Make it about them and not about wishing in general. Use the memory if I gave one. Warm, a little funny if it fits, and easy to say out loud. Give me two.
    """, words = "wish birthday speech toast farewell anniversary"),
    PromptTemplate("resume", "Fit my resume to a job", "Using only what's true", PromptTopic.WORK, """
        Fit my resume to this job: {The job post}

        My resume: {Your resume}

        First tell me honestly how well I match, and what's missing. Then rewrite my summary and the lines that matter for this job, starting each with what I did and what came of it. Only use facts I gave you: where a number would help, ask me for it. Finish with the words from the post my resume should have, and two lines I can send with it.
    """, photos = true, words = "resume cv shorten job apply linkedin"),
    PromptTemplate("mail", "Write a work email", "Clear, short, no fluff", PromptTopic.WORK, """
        Write a work email to {Who to}.

        It's about: {What it's about}
        What I need from them: {What you need}
        By when: {By when?}
        Tone: {Tone: friendly|formal|firm}

        Put what I need in the first two lines. Keep it under 120 words, with a subject line that says what it is. No "I hope this email finds you well". Then give me a one-line follow up to send if they don't reply in three days.
    """, words = "email mail office client follow"),
    PromptTemplate("notes", "Turn notes into to-dos", "From a meeting or a long chat", PromptTopic.WORK, """
        Turn these notes into something useful: {Your notes}

        I'm: {Your part in it?}

        Give me what was decided, who does what by when, and what's still open, each as a short list. Put mine first. If a task has no owner or date, mark it instead of making one up. End with a three-line message I can send to everyone.
    """, photos = true, words = "meeting notes summary minutes todo"),
    PromptTemplate("study", "Help me study for an exam", "What to do, day by day", PromptTopic.LEARNING, """
        Help me get ready for this exam: {Exam or subject}

        It's on: {When}
        Time I have each day: {Time a day: 1 hour|2 hours|4 hours|all day}
        What to cover: {Topics?}
        I'm weak at: {Weak at?}

        Start with what usually carries the most marks. Make a day by day plan with revision built in and the last day kept light. Then ask me five quick questions, one at a time, to find what I don't know, and change the plan to match.
    """, photos = true, words = "exam study test revision syllabus college"),
    PromptTemplate("quiz", "Quiz me", "On anything you're learning", PromptTopic.LEARNING, """
        Quiz me on this: {What}

        Level: {Level: easy|medium|hard|exam level}
        How many: {How many: 5|10|20}

        Ask one question at a time and wait. If I'm wrong, give me a hint before the answer. If I'm right, make the next one a little harder. At the end, tell me my score, the pattern in what I got wrong, and what to read again.
    """, photos = true, words = "quiz question practice mcq"),
    PromptTemplate("speak", "Practise a language", "A chat that corrects you", PromptTopic.LEARNING, """
        Practise {Language to learn} with me.

        My level: {My level: just starting|I know a little|I can hold a chat}
        Let's pretend: {Scene: at a restaurant|asking for directions|meeting someone|an interview|just chatting}

        Stay in the scene and keep your lines short. After each thing I say, first reply, then show me the correct way to say it if I got it wrong, with one line on why. Write how it sounds in English letters too. After ten turns, list the five phrases I should remember.
    """, words = "language speak english hindi kannada french german spanish"),
    PromptTemplate("goal", "Save up for something", "How much, by when", PromptTopic.MONEY, """
        Help me save up for this: {What for}

        It costs: {How much}
        I want it by: {By when}
        I can put aside each month: {What you can save?}
        Saved already: {Saved so far?}

        Tell me straight if it's possible, with the sum shown. If it isn't, give me the two easiest ways to make it work: a later date, or a smaller cost. Then a simple plan with a check for each month. Don't suggest investments or loans.
    """, words = "save saving goal afford"),
    PromptTemplate("statement", "Check a bill for extra charges", "Fees you didn't agree to", PromptTopic.MONEY, """
        Check this {What is it: credit card bill|phone bill|electricity bill|hospital bill|restaurant bill} for anything wrong.

        What I expected to pay: {What you expected?}

        Go line by line. List every fee, tax or charge that isn't something I bought, what it is in plain words, and whether it's normal in India. Mark anything charged twice or that doesn't add up, with the sum. Then write me a short message to ask for it to be removed. If a line isn't readable, tell me.
    """, photos = true, words = "statement bill charges fee credit card extra"),
    PromptTemplate("habit", "Start a habit", "Small enough to stick", PromptTopic.LIFE, """
        Help me start this habit: {Habit}

        Why it's failed before: {Why it failed before?}
        My day looks like: {Your day}

        Make it so small I can't say no, and tie it to something I already do. Give me the first week, what to do on the day I miss, and how to grow it after two weeks. Ask me one question first about what usually gets in the way.
    """, words = "habit wake early gym reading quit"),
    PromptTemplate("workout", "Make me a workout", "For your time and place", PromptTopic.LIFE, """
        Make me a workout for {Goal: getting stronger|losing weight|general fitness|flexibility}.

        Where: {Where: at home, no equipment|at home with dumbbells|a gym|outdoors}
        Time: {Time: 15 minutes|30 minutes|an hour}, {Days a week: 2|3|4|5} days a week
        Injuries or limits: {Injuries?}

        Give me the week, then today's session in full with sets, reps, rest and one line on doing each move right. Say what to do when it gets easy. If something I wrote needs a doctor's word first, say that before anything else.
    """, words = "workout gym exercise fitness muscle weight"),
    PromptTemplate("clean", "Get my place in order", "One room, one hour", PromptTopic.LIFE, """
        Help me clean up: {Which room or mess}

        I have: {Time: 20 minutes|an hour|an afternoon}
        The worst part is: {The worst part?}

        Give me an order to do it in, with a time for each step, so it looks better even if I stop halfway. Tell me what to throw without thinking. For stains or smells, only use things found in an Indian home, and warn me about anything I must not mix.
    """, photos = true, words = "clean cleaning room stain organise"),
    PromptTemplate("vent", "Talk something through", "It listens before it advises", PromptTopic.LIFE, """
        I want to talk something through: {What happened}

        Right now I want: {I want: to be heard|honest advice|to see their side|help calming down}

        Don't jump to solutions. First say back what you understood in two lines, then ask me one question at a time. When I ask what to do, be kind but honest, including if I'm partly wrong. If it sounds serious, tell me who I could really talk to in India.
    """, words = "talk sad stress friend fight feel relationship"),
    PromptTemplate("plan", "Plan a party or an outing", "Food, cost and who does what", PromptTopic.LIFE, """
        Plan this for me: {What are you planning}

        People: {How many are coming}
        When and where: {When and where}
        Budget: {Budget?}

        Give me a simple plan: a timeline for the day, food with amounts for this many people, a shopping list with rough prices in India, and a split of jobs between friends. Then the two things most likely to go wrong and how to be ready. End with the invite message.
    """, words = "party birthday event outing host guests"),
)
