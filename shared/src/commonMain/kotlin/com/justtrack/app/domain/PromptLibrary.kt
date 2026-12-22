package com.justtrack.app.domain

/** The ones that come with the app: everyday things, each written to get a useful answer the first time. */
object PromptLibrary {
    val all: List<PromptTemplate> = listOf(
        PromptTemplate("cook", "What can I cook?", "From what's in the kitchen", PromptTopic.FOOD, """
            What can I cook with this: {What's in the kitchen}

            I eat: {What I eat: anything|vegetarian|vegan|eggs are fine|no beef or pork}
            I have {Time: 15 minutes|30 minutes|an hour}, and it's for {How many people: 1|2|3|4 or more}.
            I'm in the mood for: {Mood?}

            Give me three dishes, one line each, saying which one you'd make. Assume I have salt, oil and basic spices. Then ask which one I want, and give me that recipe in short numbered steps with amounts.
        """, photos = true, words = "recipe cook dinner lunch breakfast fridge food kitchen"),
        PromptTemplate("meals", "Plan my week's meals", "With one shopping list", PromptTopic.FOOD, """
            Plan my {Which meals: dinners|lunches and dinners|all meals} for the next {How many days: 3|5|7} days.

            I eat: {What I eat: anything|vegetarian|vegan|eggs are fine|no beef or pork}
            People: {How many people: 1|2|3|4 or more}
            Budget: {Budget?}
            Don't include: {What to avoid?}

            Keep each meal under 40 minutes, use the same ingredients more than once so nothing goes to waste, and finish with one shopping list grouped by shelf, with amounts.
        """, words = "meal meals diet groceries weekly protein"),
        PromptTemplate("trip", "Plan a trip", "Day by day, without rushing", PromptTopic.TRAVEL, """
            Plan a trip to {Where}.

            When: {When}
            Starting from: {Starting from?}
            Who's going: {Who's going?}
            Budget: {Budget?}
            We like: {What we like?}

            Go day by day with a morning, an afternoon and an evening. Keep places that are near each other on the same day, give real travel times, and leave some time free. For each day name one local thing to eat and one thing to book ahead. End with what this would roughly cost and what to pack for the weather then. Tell me what I should check myself, like opening days and road closures.
        """, words = "trip travel itinerary spiti goa manali kaza vacation"),
        PromptTemplate("weekend", "Something to do this weekend", "Near you, that suits you", PromptTopic.TRAVEL, """
            Give me ideas for {When: this evening|Saturday|Sunday|the whole weekend} in or near {City}.

            With: {Who with: alone|friends|partner|family|kids}
            Budget for each person: {Budget?}
            I feel like: {Mood: something calm|going outdoors|good food|something new}

            Give me four, each with what it is, how long it takes and why it fits. One of them should be free. Say which one you'd pick. Don't make up events: if you're not sure something is on, tell me what to look up.
        """, words = "weekend outing date"),
        PromptTemplate("choose", "Which one should I buy?", "The best for your use and budget", PromptTopic.BUYING, """
            Help me choose this: {What are you buying}

            Budget: {Budget}
            I'll use it for: {What for}
            I care most about: {What matters most?}
            I'm looking at: {Any in mind?}

            Give me your top pick, one cheaper choice and one worth stretching for. For each: why, and the one thing people complain about. Tell me what features I can ignore at this budget. Check today's prices in India if you can, and say so if you can't.
        """, words = "best phone laptop buy headphones under compare tv earbuds"),
        PromptTemplate("worth", "Is it worth buying?", "An honest yes, no or wait", PromptTopic.BUYING, """
            Should I buy this: {What}

            Price: {Price?}
            Why I want it: {Why I want it}
            What I use now: {What I use now?}

            Argue against it first, honestly. Then say yes, no or wait, with the reason in two lines. If wait, say for what: a sale, a newer model, or used. Tell me a fair price for it in India and what else that money could get me.
        """, words = "worth buying upgrade"),
        PromptTemplate("message", "Write a message", "The right words, ready to send", PromptTopic.WRITING, """
            Write a message to {Who to}.

            What I need to say: {What to say}
            Tone: {Tone: friendly|polite|firm|sorry|funny}
            It goes on: {Where: WhatsApp|email|text}
            Language: {Language?}

            Give me two versions, one short and one a little warmer. Make them sound like a person wrote them: plain words, no "I hope this finds you well". Only the messages, nothing else.
        """, words = "message email write reply letter"),
        PromptTemplate("refund", "Get my money back", "A complaint that gets answered", PromptTopic.WRITING, """
            Write a complaint to {Company}.

            What went wrong: {What went wrong}
            Order or ticket number and date: {Order details?}
            What I want: {What I want: a refund|a replacement|a repair|the charge reversed}
            What they've said so far: {What they said?}

            Keep it short, factual and firm, with the dates in order and one clear thing they must do by a date. Then tell me where to go next in India if they don't reply, and what proof to keep.
        """, words = "refund complaint cancel return"),
        PromptTemplate("better", "Make my writing better", "Fixed, still sounding like you", PromptTopic.WRITING, """
            Make this better and keep it sounding like me: {Your text}

            It's for: {Who reads it?}
            Make it: {Make it: clearer|shorter|more formal|friendlier}

            Give me the new version first. Then list the three biggest changes and why, so I learn from it. Don't add facts I didn't write.
        """, words = "rewrite grammar essay post caption linkedin"),
        PromptTemplate("day", "Sort out my day", "What to do first, what can wait", PromptTopic.WORK, """
            Here's everything on my mind today: {Everything on your mind}

            I have: {Time you have?}
            My energy is: {Energy: high|okay|low}

            Pick the three things that matter most and put them in order, with a rough time for each. Break the hardest one into a first step I can do in ten minutes. Tell me what can wait or be dropped. Keep the whole answer short enough to read on a phone.
        """, words = "day todo schedule productivity routine"),
        PromptTemplate("interview", "Practise an interview", "One question at a time", PromptTopic.WORK, """
            Interview me for this job: {Which job}

            About me: {About me}
            Kind of round: {Kind of round: HR|technical|manager|first call}

            Ask one question at a time and wait for my answer. After each one, tell me what worked, what was weak, and a stronger way to say it using only what I told you. After six questions, give me a score out of 10 and the two things to practise.
        """, words = "interview job resume cv career hr"),
        PromptTemplate("raise", "Ask for something at work", "A raise, leave or a change", PromptTopic.WORK, """
            Help me ask my manager for {What: a raise|leave|a new role|less work|working from home}.

            My case: {Your reasons}
            What they might say no to: {What might they say?}

            Write what I should say out loud in under a minute, and a short email for afterwards. Then give me the three answers I'm likely to hear and a calm reply to each.
        """, words = "raise leave manager appraisal"),
        PromptTemplate("explain", "Explain it simply", "Anything, at your level", PromptTopic.LEARNING, """
            Explain this to me: {What}

            I know: {How much you know: nothing|a little|the basics well}
            I need it for: {What for?}

            Start with the idea in two plain sentences. Then one everyday example, then the detail, with each new word explained as it comes up. Finish with the mistake most people make about it, and ask me one question to check I got it.
        """, words = "explain meaning understand difference"),
        PromptTemplate("paper", "Explain this paper", "A letter, bill, slip or form", PromptTopic.LEARNING, """
            Explain this {What is it: letter|bill|salary slip|contract|form|report} to me in plain words.

            I'm worried about: {What worries you?}

            Tell me what it says in three lines, what I have to do and by when, what it costs me, and anything unusual or worth questioning, quoting the exact words. If any part of the photo isn't clear, say so instead of guessing.
        """, photos = true, words = "salary slip contract policy insurance form document notice"),
        PromptTemplate("learn", "Learn something new", "A plan you'll really follow", PromptTopic.LEARNING, """
            Teach me this: {What}

            I have {Time a day: 15 minutes|30 minutes|an hour} a day for {How long: a week|2 weeks|a month}.
            I'm at: {Where I am: starting from zero|some basics|getting rusty}
            I want to be able to: {What for?}

            Make a day by day plan where every day ends with something I can do or show, not just read. Use free material. Then give me day 1 right now, in full, and wait for me to say it's done.
        """, words = "learn course study exam language python guitar"),
        PromptTemplate("cut", "Where could I spend less?", "From your last 30 days", PromptTopic.MONEY, """
            Here's what I spent in the last 30 days:
            {What I spent}

            Don't touch: {What I won't give up?}
            I'd like to save: {How much to save?}

            Find the three places where I'd miss the money least. For each, say what to change this week and roughly how much it saves in a month. Be honest if my spending already looks fine. No lectures, and nothing about investing.
        """, words = "budget spending save saving expenses"),
        PromptTemplate("subs", "Which subscriptions to drop?", "Keep, pause or cancel", PromptTopic.MONEY, """
            These are my subscriptions:
            {What I pay for}

            I use these the most: {Most used?}

            Sort them into keep, pause and cancel, with one line why. Point out any that do the same job, any that are cheaper as a yearly or family plan in India, and any I might get free with a phone plan or card. Tell me how to cancel the ones to drop, and what I'd save in a year.
        """, words = "subscription netflix ott"),
        PromptTemplate("decide", "Help me decide", "When you're going in circles", PromptTopic.LIFE, """
            I can't decide: {What are you deciding}

            I'm leaning towards: {Leaning towards?}
            What matters to me: {What matters?}

            Ask me three short questions, one at a time. Then tell me what you'd do in my place and why, what I'd lose by it, and what would change your mind. Don't give me a pros and cons table.
        """, words = "decide should choice"),
        PromptTemplate("fix", "Fix something at home", "Before calling someone", PromptTopic.LIFE, """
            Help me fix this: {What's wrong}

            It is: {Make or model?}
            I've tried: {What you've tried?}

            Start with the most likely cause and the safest, easiest check. One step at a time, and wait for what I find. Tell me clearly when it's not safe to do myself, and what a repair should cost in India so I'm not overcharged.
        """, photos = true, words = "fix repair broken error problem"),
        PromptTemplate("gift", "Find a gift", "That isn't a mug", PromptTopic.LIFE, """
            Find a gift for {Who for}.

            For: {Occasion: birthday|wedding|housewarming|festival|just because}
            Budget: {Budget}
            They like: {What they like}
            They already have: {What to avoid?}

            Give me five, from safe to surprising, with why each one fits them and roughly what it costs in India. One should be something to do together instead of a thing. No mugs, no photo frames. Say which one you'd give.
        """, words = "gift birthday present wedding"),
        PromptTemplate("doctor", "Get ready for the doctor", "So you don't forget anything", PromptTopic.LIFE, """
            I'm seeing a doctor about this: {What's the problem}

            Since: {Since when?}
            Medicines and past problems: {Medicines or history?}

            Don't diagnose me. Turn this into a short note I can read out, then give me the five most useful questions to ask, and what to bring along. Tell me if anything I wrote means I shouldn't wait for the appointment.
        """, words = "doctor health medicine symptoms"),
    ).plus(morePrompts).map { it.copy(text = it.text.trimIndent().trim()) }

    /** For a question that has no template: the words typed, asked well. */
    fun plain(question: String) = PromptTemplate(
        "plain", question.trim().take(60), "", PromptTopic.LIFE,
        question.trim().replace("{", "(").replace("}", ")") +
            "\n\nAlso know this: {Anything it should know?}\n\nGive me the useful part first, in plain words. If something important is missing, ask me before you answer.",
    )
}
