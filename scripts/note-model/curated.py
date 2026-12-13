# Hand-written training items: things people in India type as an expense note.
# Each kind is a general bucket; the app maps it to the user's own category.
W = lambda s: [x.strip() for x in s.split(",") if x.strip()]

KINDS = {
"food": W("""
biryani, biriyani, chicken biryani, mutton biryani, veg biryani, egg biryani, dum biryani, hyderabadi biryani, ambur biryani,
meals, lunch, dinner, breakfast, brunch, thali, veg thali, south indian meals, full meals, mini meals, rice meals, kerala meals,
dosa, masala dosa, ghee roast, set dosa, rava dosa, onion uttapam, uttapam, idli, idly, vada, medu vada, pongal, upma, poha, puri, poori,
chapati, chapathi, roti, naan, butter naan, kulcha, paratha, parotta, porotta, kerala parotta, aloo paratha, appam, puttu, idiyappam,
fried rice, chicken fried rice, egg fried rice, noodles, hakka noodles, schezwan noodles, manchurian, gobi manchurian, chilli chicken,
chicken curry, butter chicken, paneer butter masala, kadai paneer, palak paneer, dal, dal makhani, dal tadka, rajma chawal, chole bhature,
chole, pav bhaji, misal pav, curd rice, lemon rice, sambar rice, rasam, fish curry, fish fry, prawns, mutton curry, chicken 65, tandoori,
tandoori chicken, kebab, kabab, shawarma, shawarma roll, kathi roll, egg roll, chicken roll, momos, momo, veg momos, burger, cheese burger,
pizza, dominos, domino's, pizza hut, mcdonalds, mcd, kfc, burger king, subway, wrap, sandwich, club sandwich, pasta, white sauce pasta,
mess, mess bill, canteen, hostel mess, tiffin, lunch box, dabba, food, food court, restaurant, hotel food, dhaba, buffet, swiggy, zomato,
dinner with friends, team lunch, office lunch, party food, mandi, alfaham, al faham, grill chicken, porotta beef, beef fry, kappa, sadya,
khichdi, pulao, jeera rice, ghee rice, paneer tikka, malai tikka, soup, hot and sour soup, salad, falafel, hummus, sushi, ramen, taco,
burrito, nachos, fries with meal, meal combo, kfc bucket, wow momo, behrouz, faasos, box8, eatsure, meghana, paradise biryani, a2b,
saravana bhavan, haldiram meal, rameshwaram cafe, empire, truffles, chai point meal, dinner party, family dinner, eat out, eating out
"""),
"snacks": W("""
lays, lay's, chips, potato chips, kurkure, bingo, uncle chips, pringles, doritos, cheetos, too yumm, haldiram, haldirams namkeen, namkeen,
bhujia, aloo bhujia, mixture, murukku, chakli, banana chips, nendran chips, peanuts, masala peanuts, chana, roasted chana, makhana,
biscuit, biscuits, parle g, good day, oreo, hide and seek, bourbon, marie gold, dark fantasy, cookies, cookie, rusk, cake, cupcake, pastry,
brownie, muffin, donut, doughnut, chocolate, dairy milk, kitkat, kit kat, 5 star, munch, perk, snickers, ferrero, cadbury, toblerone,
candy, toffee, lollipop, gems, ice cream, icecream, kulfi, cone, cornetto, magnum, softy, sundae, mcflurry, popsicle, gola,
samosa, kachori, pakoda, pakora, bajji, bhajji, bonda, puffs, egg puffs, veg puffs, cutlet, spring roll, pani puri, golgappa, puchka,
bhel, bhel puri, sev puri, dahi puri, chaat, papdi chaat, vada pav, dabeli, popcorn, nachos snack, sweets, mithai, laddu, ladoo, jalebi,
gulab jamun, rasgulla, barfi, kaju katli, halwa, mysore pak, payasam, kheer, snack, snacks, evening snacks, tea snacks, bakery, bakery items,
cream bun, bun, puff, khari, nankhatai, sukha bhel, maggi snack, cup noodles, popcorn at movie, chikki, energy bar, protein bar, granola bar
"""),
"drinks": W("""
tea, chai, coffee, filter coffee, cold coffee, cappuccino, latte, espresso, americano, starbucks, third wave, blue tokai, ccd, cafe coffee day,
chai point, chaayos, tea and snacks, juice, fresh juice, orange juice, mosambi juice, watermelon juice, sugarcane juice, cane juice,
lime juice, lime soda, nimbu pani, lemonade, milkshake, shake, oreo shake, chocolate shake, falooda, lassi, buttermilk, chaas, mojito,
smoothie, coconut water, tender coconut, elaneer, soda, coke, coca cola, pepsi, sprite, thums up, fanta, limca, maaza, frooti, slice,
red bull, monster, sting, energy drink, bisleri, water bottle, mineral water, kinley, aquafina, paper boat, tropicana, real juice,
bubble tea, boba, iced tea, hot chocolate, badam milk, rose milk, jigarthanda, sharbat, kokum, beer, wine, whisky, rum, vodka, alcohol,
liquor, bar, pub, kingfisher, bira, budweiser
"""),
"groceries": W("""
groceries, grocery, kirana, vegetables, veggies, sabzi, onion, onions, tomato, tomatoes, potato, potatoes, carrot, beans, cabbage,
cauliflower, brinjal, ladies finger, okra, spinach, palak, coriander, curry leaves, ginger, garlic, green chilli, capsicum, cucumber,
lemon, fruits, fruit, banana, bananas, apple, apples, orange, oranges, mango, mangoes, grapes, papaya, watermelon, pomegranate, guava,
pineapple, rice, rice bag, sona masoori, basmati, atta, aashirvaad atta, wheat flour, maida, rava, sooji, besan, dal packet, toor dal,
moong dal, chana dal, urad dal, masoor dal, rajma, sugar, salt, jaggery, oil, cooking oil, sunflower oil, coconut oil, groundnut oil,
ghee, butter, amul butter, cheese, paneer, curd, dahi, milk, milk packet, nandini milk, amul milk, milma, bread, brown bread, jam,
peanut butter, honey, oats, cornflakes, muesli, tea powder, tea leaves, coffee powder, bru, nescafe, masala, garam masala, chilli powder,
turmeric, haldi, jeera, mustard, spices, maggi, noodles packet, pasta packet, ketchup, sauce, pickle, papad, dry fruits, almonds, badam,
cashew, kaju, raisins, dates, walnuts, flax seeds, chia seeds, frozen peas, sweet corn, mushroom, tofu, soya chunks, chicken, chicken kg,
mutton, fish, fish market, prawns raw, meat, meat shop, licious, fresh to home, blinkit, zepto, instamart, bigbasket, bb now, jiomart,
dmart, d mart, more supermarket, ratnadeep, reliance fresh, star bazaar, spencer's, supermarket, provisions, monthly groceries, ration
"""),
"eggs": W("""
eggs, egg, egg tray, eggs tray, dozen eggs, 6 eggs, 12 eggs, 30 eggs, egg crate, brown eggs, country eggs, nattu kozhi egg, desi eggs,
eggoz, egg packet, half dozen eggs, boiled eggs pack
"""),
"tech": W("""
logitech, logitech mouse, logitech mx master, mx master, mx keys, mouse, wireless mouse, gaming mouse, keyboard, mechanical keyboard,
keychron, mouse pad, mousepad, monitor, laptop, macbook, macbook air, macbook pro, dell laptop, hp laptop, lenovo, thinkpad, asus, acer,
iphone, iphone case, airpods, apple watch, ipad, samsung, galaxy, oneplus, nothing phone, pixel, redmi, xiaomi, realme, vivo, oppo,
phone, mobile, smartphone, phone cover, back cover, phone case, screen guard, tempered glass, screen protector, charger, fast charger,
usb c cable, type c cable, cable, lightning cable, adapter, power bank, earphones, earbuds, tws, headphones, headset, boat, boat earbuds,
boat airdopes, jbl, sony headphones, sennheiser, noise, noise watch, smartwatch, fitbit, speaker, bluetooth speaker, soundbar, pendrive,
pen drive, usb drive, hard disk, ssd, external ssd, sd card, memory card, ram, graphics card, gpu, processor, cpu, motherboard, router,
wifi router, tp link, extension board, usb hub, dongle, hdmi cable, webcam, microphone, mic, tripod, ring light, camera, gopro, kindle,
playstation, ps5, xbox, nintendo switch, controller, game, steam, gpu upgrade, laptop stand, laptop bag, cooling pad, stylus, apple pencil,
printer, ink cartridge, trimmer battery, electronics, gadget, gadgets, croma, reliance digital, vijay sales, amazon electronics,
software, app subscription, icloud, google one, chatgpt, claude, github copilot, domain, hosting, aws, vercel, figma, notion, adobe,
windows license, antivirus, vpn, phone repair, laptop repair, screen replacement, battery replacement, service center
"""),
"recharge": W("""
recharge, mobile recharge, phone recharge, prepaid recharge, jio recharge, airtel recharge, vi recharge, bsnl recharge, data pack,
data recharge, postpaid bill, jio fiber, airtel fiber, act fibernet, broadband, wifi bill, internet bill, dth recharge, tata play,
sun direct, airtel dth, dish tv, sim card, new sim, talktime
"""),
"household": W("""
scissors, masking tape, tape, cello tape, cellotape, duct tape, double sided tape, glue, fevicol, fevikwik, super glue, bulb, led bulb,
tube light, batteries, battery, aa batteries, aaa batteries, duracell, eveready, extension cord, plug, switch, fan, table fan, iron box,
bucket, mug, broom, mop, mop stick, dustpan, dustbin, garbage bags, trash bags, cleaning, harpic, lizol, colin, vim, vim bar, pril,
dishwash, dish soap, scrub, scotch brite, sponge, detergent, surf excel, ariel, tide, rin, washing powder, fabric conditioner, comfort,
phenyl, naphthalene balls, mosquito coil, good knight, all out, hit spray, odomos, room freshener, air freshener, odonil, candles, matchbox,
lighter, hanger, hangers, clothes clips, cloth pegs, rope, drying stand, curtain, curtains, bedsheet, bed sheet, pillow, pillow cover,
blanket, mattress, doormat, towel, napkins, tissue, tissues, tissue paper, paper towel, toilet paper, aluminium foil, cling wrap,
container, containers, tiffin box, water bottle steel, flask, pressure cooker, kadai, tawa, pan, non stick pan, knife, kitchen knife,
peeler, spoon, spoons, plates, glasses, cups, bowl, cutting board, chopping board, gas cylinder, lpg, gas refill, indane, bharat gas,
hp gas, induction, kettle, electric kettle, mixer, mixie, grinder, plumber, electrician, carpenter, repair, tap repair, lock, padlock,
key duplicate, nails, hammer, screwdriver, drill, tools, hooks, wall hooks, command hooks, storage box, shelf, rack, shoe rack,
table, chair, furniture, ikea, pepperfry, home decor, plant, plants, pot, flower pot, soil, cleaning lady, maid, maid salary, house help,
cook salary, laundry, dry cleaning, ironing, press clothes, pest control, water can, water can refill
"""),
"stationery": W("""
pen, pens, pencil, pencils, eraser, sharpener, notebook, notebooks, notepad, diary, register, a4 sheets, a4 paper, chart paper,
sticky notes, post it, highlighter, marker, sketch pens, stapler, staples, stapler pins, paper clips, file, files, folder, envelope,
geometry box, scale, ruler, calculator, whiteboard, whiteboard marker, glue stick, scissors and tape, stationery, stationary, xerox,
photocopy, print, printout, prints, lamination, spiral binding, binding, id card, passport photo, photo print, courier, post office,
speed post, stamp paper
"""),
"toiletry": W("""
soap, bath soap, dove, lux, pears, dettol soap, lifebuoy, santoor, body wash, shower gel, shampoo, head and shoulders, clinic plus,
sunsilk, pantene, conditioner, hair oil, parachute, coconut hair oil, face wash, himalaya face wash, cetaphil, moisturiser, moisturizer,
body lotion, nivea, vaseline, sunscreen, lip balm, deodorant, deo, perfume, body spray, axe, fogg, wild stone, toothpaste, colgate,
sensodyne, close up, toothbrush, mouthwash, listerine, floss, razor, gillette, shaving cream, shaving foam, aftershave, trimmer, beard oil,
comb, hair gel, hair wax, sanitary pads, pads, whisper, stayfree, tampons, menstrual cup, cotton, cotton buds, ear buds, hand wash,
handwash, sanitizer, hand sanitizer, wet wipes, face mask sheet, serum, minimalist, the derma co, mamaearth, nykaa, kajal, lipstick,
makeup, nail polish, nail cutter, hair dye, toiletries, toiletry
"""),
"health": W("""
medicine, medicines, tablets, tablet strip, pharmacy, medical shop, medplus, apollo pharmacy, 1mg, pharmeasy, netmeds, dolo, dolo 650,
crocin, paracetamol, calpol, combiflam, vicks, vicks vaporub, strepsils, cough syrup, benadryl, digene, eno, gelusil, ors, electral,
vitamin, vitamins, multivitamin, vitamin d, b complex, becosules, zincovit, omega 3, fish oil, whey protein, protein powder, creatine,
band aid, bandage, dettol, savlon, antiseptic, ointment, volini, moov, iodex, thermometer, bp machine, glucometer, inhaler, eye drops,
doctor, doctor fees, consultation, clinic, hospital, hospital bill, opd, dentist, dental, tooth cleaning, root canal, eye checkup,
spectacles, glasses frame, contact lens, lens solution, blood test, lab test, thyagarocare, health checkup, scan, x ray, xray, mri,
ultrasound, physiotherapy, physio, therapy, therapist, counselling, vaccine, vaccination, injection, health insurance, practo,
haircut, hair cut, salon, barber, beard trim, spa, massage, facial, threading, waxing, manicure, pedicure, parlour
"""),
"transport": W("""
uber, ola, rapido, rapido bike, bike taxi, auto, auto rickshaw, autorickshaw, cab, taxi, namma yatri, blusmart, uber auto, ola auto,
metro, metro card, metro recharge, namma metro, delhi metro, bmtc, bus, bus ticket, bus pass, ksrtc bus local, local train, train ticket local,
suburban, mmts, parking, parking fee, toll, fastag, fastag recharge, bike rent, yulu, bounce, vogo, rental bike, ferry, rickshaw,
porter, shuttle, office cab, ride, travel to office, commute
"""),
"fuel": W("""
petrol, fuel, diesel, cng, petrol bunk, petrol pump, indian oil, iocl, hp petrol, bharat petroleum, bpcl, shell petrol, full tank,
fuel refill, ev charging, charging station, power petrol, xtra premium
"""),
"travel": W("""
flight, flight ticket, flights, air ticket, indigo, air india, akasa, spicejet, vistara, airport, airport cab, train ticket, irctc,
tatkal, sleeper ticket, 3ac, 2ac, rajdhani, vande bharat, bus ticket trip, redbus, ksrtc, volvo bus, sleeper bus, hotel, hotel room,
hotel booking, oyo, airbnb, hostel stay, zostel, homestay, resort, stay, makemytrip, goibibo, cleartrip, booking.com, agoda, trip,
tour, travel, vacation, holiday, goa trip, manali, ooty, munnar, coorg, visa, passport, travel insurance, luggage, suitcase, backpack,
trekking, trek, sightseeing, entry ticket, boating, safari, guide fees, souvenir, road trip
"""),
"clothes": W("""
clothes, clothing, shirt, shirts, t shirt, tshirt, tee, polo, jeans, trousers, pants, chinos, shorts, track pants, joggers, kurta, kurti,
saree, sari, salwar, dupatta, lehenga, sherwani, dhoti, mundu, jacket, hoodie, sweatshirt, sweater, blazer, suit, innerwear, underwear,
vest, bra, socks, cap, hat, belt, wallet, shoes, sneakers, running shoes, sandals, slippers, chappal, flip flops, crocs, heels, boots,
nike, adidas, puma, reebok, skechers, bata, woodland, levis, levi's, h&m, zara, uniqlo, max fashion, pantaloons, westside, lifestyle,
trends, myntra, ajio, flipkart fashion, decathlon clothes, allen solly, peter england, van heusen, raymond, tailor, stitching, alteration,
watch strap, sunglasses, ray ban, bag, handbag, jewellery, earrings, ring, chain, bangles
"""),
"entertainment": W("""
movie, movies, movie ticket, film, cinema, pvr, inox, cinepolis, bookmyshow, book my show, netflix, prime video, amazon prime, hotstar,
disney hotstar, jiocinema, sonyliv, zee5, spotify, youtube premium, apple music, gaana, concert, concert ticket, standup, stand up comedy,
show, event, event ticket, gaming, games, bowling, arcade, go karting, gokarting, timezone, smaaash, escape room, paintball, theme park,
wonderla, water park, museum, zoo, club, club entry, cover charge, party, night out, karaoke, board games, playstation game, steam game,
pubg, bgmi, free fire, uc purchase, valorant, play store, app store purchase, magazine, subscription
"""),
"bills": W("""
electricity bill, bescom, kseb, tneb, msedcl, power bill, water bill, gas bill, piped gas, emi, loan emi, credit card bill, insurance premium,
lic, rent, house rent, pg rent, pg fees, hostel fees, maintenance, society maintenance, property tax, bill payment, utility bill,
current bill, newspaper, newspaper bill, milk bill monthly, cable bill
"""),
"education": W("""
college fees, tuition, tuition fees, school fees, exam fees, exam fee, semester fees, course, online course, udemy, coursera, unacademy,
byjus, coaching, coaching fees, classes, workshop, seminar, certification, gre, ielts, toefl, gate exam, application fee, lab fees,
college, college work, college works, project, project work, assignment, record book, lab coat, lab manual, internship fees,
library fine, library, books for college, textbook
"""),
"books": W("""
book, books, novel, textbook, kindle book, comic, comics, manga, notebook novel, bookshop, bookstore, crossword, sapna book house,
higginbothams, amazon books, second hand books, magazine book, ebook, audible, storytel, books and stationery
"""),
"sports": W("""
gym, gym fees, gym membership, cult fit, cultfit, cult, yoga, yoga class, zumba, swimming, swimming pool, badminton, shuttle cock,
shuttlecock, badminton racket, racket, football, football turf, turf, turf booking, playo, cricket, cricket bat, cricket ball,
tennis, tennis balls, table tennis, basketball, volleyball, cycling, cycle, bicycle, cycle repair, running, marathon, marathon registration,
sports, sports shoes, jersey, decathlon, nivia, yonex, dumbbells, resistance band, yoga mat, skipping rope, protein shaker, trekking shoes,
chess, chess.com, skating, boxing, martial arts, karate
"""),
"pets": W("""
dog food, cat food, pedigree, whiskas, drools, royal canin, pet food, pet shop, vet, veterinary, vet fees, dog grooming, pet grooming,
dog belt, leash, collar, cat litter, litter, fish food, aquarium, bird seed, pet toys, dog treats, pet vaccine, kennel, pet
"""),
"car": W("""
car service, car wash, bike service, bike wash, servicing, oil change, engine oil, tyre, tyres, tyre puncture, puncture, air filling,
car insurance, bike insurance, vehicle insurance, pollution check, puc, car parts, bike parts, spare parts, brake pads, chain lube,
helmet, car accessories, seat cover, car battery, mechanic, garage, workshop car, alignment, wheel balancing, rto, driving licence,
driving license, driving school, number plate, car emi
"""),
"gifts": W("""
gift, gifts, birthday gift, wedding gift, anniversary gift, present, gift card, flowers, bouquet, ferns n petals, fnp, igp, archies,
greeting card, birthday cake for, cake for friend, return gift, gift wrap, donation, charity, temple, offering, hundi, church offering,
dakshina, wedding shagun, shagun, moi
"""),
}
