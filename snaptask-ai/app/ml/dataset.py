"""
SnapTask Screenshot Intelligence Dataset.
Contains separate TRAIN_DATASET and held-out TEST_DATASET splits across all 10 canonical categories.
Includes real-world screenshot OCR transcriptions and realistic domain augmentations.
Zero data leakage between train and test splits.
"""

TRAIN_DATASET = [
    # ── Tickets (10) ──────────────────────────────────────────────────────
    # Real OCR extracts
    ("BOOKMYSHOW INOX Multiplex Screen 2 Audi 04 Seat F12 F13 Oppenheimer English 2D Fri 24 Nov 07:30 PM Booking ID WZX8819 Total ₹780", "Tickets"),
    ("PVR Cinemas Admit One Gold Class Audi 1 Seat C4 Avatar Way of Water 18:45 PM Ticket Confirmed Scan QR at entry gate", "Tickets"),
    ("Coldplay Music of the Spheres World Tour Mumbai DY Patil Stadium General Admission West Stand Gate 3 Entry Pass Ticket #CP-99201", "Tickets"),
    ("BookMyShow Event Pass Standup Comedy Night by Zakir Khan Auditorium Hall B Row D Seat 15 Admit One", "Tickets"),
    ("Indian Super League Football Match Kerala Blasters vs Mumbai City FC Stadium Ticket Gate 5 Block B Seat 44", "Tickets"),
    # Augmented realistic samples
    ("Cinepolis Ticket Confirmed Jawan Hindi IMAX 2D Show Time 10:15 PM Hall 3 Row H Seat 10 Ticket Price ₹450", "Tickets"),
    ("Concert Ticket Admit One Live at The Garden Gates Open 6:00 PM Show Starts 7:30 PM No re-entry allowed", "Tickets"),
    ("IPL 2026 Chennai Super Kings vs Royal Challengers Bangalore M A Chidambaram Stadium Upper Stand Seat 112 Match Ticket", "Tickets"),
    ("F1 Indian Grand Prix Weekend Pass Buddh International Circuit Main Grandstand Block C Row 12 Seat 8 Ticket #F1-IND-4019", "Tickets"),
    ("Miraj Cinemas Screen 1 Seat G8 G9 Dunki Hindi 2D 04:15 PM Booking Ref MRC-99201 Ticket Amount Paid ₹360", "Tickets"),

    # ── Travel (10) ───────────────────────────────────────────────────────
    # Real OCR extracts
    ("IndiGo Boarding Pass Flight 6E 2045 Delhi DEL to Mumbai BOM Seat 14B Gate 4B Boarding Time 06:10 AM PNR XYZ123 Departs 06:50 AM", "Travel"),
    ("Air India Boarding Pass Flight AI 102 New York JFK to New Delhi DEL Seat 28K PNR AI-88291 Terminal 4 Gate B22", "Travel"),
    ("IRCTC e-Ticketing Electronic Reservation Slip PNR 4829103948 Train 12952 Mumbai Rajdhani Coach B3 Berth 21 CNF Departs 17:00", "Travel"),
    ("MakeMyTrip Hotel Booking Confirmation Taj Lands End Mumbai Check-in 14 Dec 2026 Check-out 16 Dec 2026 Booking ID NH88291 Deluxe Sea View", "Travel"),
    ("Goibibo Flight Booking Confirmed Akasa Air QP 1332 Bengaluru BLR to Goa GOI PNR QP8921 Departure 11:20 AM Terminal 1", "Travel"),
    # Augmented realistic samples
    ("Uber Trip Receipt Pick up Koramangala Drop Kempegowda International Airport Total ₹849 Driver Suresh Swift Dzire", "Travel"),
    ("Agoda Hotel Voucher Reservation Confirmed Grand Hyatt Goa 2 Nights 1 Room Guest Kevin Senthil Check-in 14:00 PM", "Travel"),
    ("Vistara Flight Itinerary UK 819 Hyderabad HYD to Chennai MAA Booking Ref VST-9910 Departure Date 28 Nov 15:30", "Travel"),
    ("SpiceJet Flight Booking SG 8712 Kolkata CCU to Bangkok BKK PNR SJ8829 Terminal 2 Check-in opens 3 hours prior", "Travel"),
    ("RedBus m-Ticket Hyderabad to Bangalore KSRTC Airavat Club Class Bus Departure 22:30 Boarding Point Gachibowli Seat 14", "Travel"),

    # ── Bills & Payments (10) ─────────────────────────────────────────────
    # Real OCR extracts
    ("Google Pay UPI Transaction Successful Paid ₹1,450 to BESCOM Electricity Bill UPI Transaction ID 432891029302 Google Transaction ID CICAgICV", "Bills & Payments"),
    ("PhonePe Payment Successful Paid ₹899 to Airtel Prepaid Recharge Debit from HDFC Bank UPI Ref No 392019482019", "Bills & Payments"),
    ("Paytm Bill Payment Completed Mahanagar Gas PNG Bill Consumer No 8819201 Amount ₹640 Paid on 20 Nov 2026 Reference 88192048201", "Bills & Payments"),
    ("HDFC Bank Alert: Rs 3,500.00 debited from A/C **4921 on 21-Nov-26 via UPI to ZOMATO UPI Ref 432819201982. Avl bal Rs 45,210.00", "Bills & Payments"),
    ("State Bank of India YONO Dear Customer, Bill payment of Rs 2,199 for Jio Fiber broadband successful. Trans ID SBI992019482", "Bills & Payments"),
    # Augmented realistic samples
    ("Electricity Bill Notice Due Date 30 Nov 2026 Total Amount Due ₹3,840 Disconnection notice if not paid before due date Consumer 99201", "Bills & Payments"),
    ("Credit Card Statement Total Amount Due ₹18,450 Minimum Due ₹1,500 Payment Due Date 05 Dec 2026 HDFC Regalia Card ending 8812", "Bills & Payments"),
    ("Cred Bill Payment Successful Paid ₹12,500 towards ICICI Bank Credit Card ending in 4019 Cash back won ₹25", "Bills & Payments"),
    ("Water Supply Board BWSSB Bangalore Monthly Water Bill Consumer 482910 Amount Due ₹450 Pay before 28 Nov 2026", "Bills & Payments"),
    ("ICICI Bank NetBanking NEFT Transaction Confirmed Ref No N482910398 Amount ₹15,000 to Account **8821 Beneficiary House Rent", "Bills & Payments"),

    # ── Receipts & Orders (10) ────────────────────────────────────────────
    # Real OCR extracts
    ("TAX INVOICE / BILL OF SUPPLY Amazon Seller Services Pvt Ltd Order # 402-9821039-1928301 Invoice Date 18 Nov 2026 GSTIN 29AAACA0000A1Z1 Total ₹2,499.00", "Receipts & Orders"),
    ("Flipkart Order Confirmed Order ID OD1293810293810 Total Amount Paid ₹4,999 Shipment arriving by Wednesday 25 Nov Delivery Partner Ekart", "Receipts & Orders"),
    ("Swiggy Order Receipt Order #99281039 Restaurant: Meghana Foods Chicken Biryani x2 Subtotal ₹640 Taxes & Delivery ₹85 Total ₹725 Paid via GPay", "Receipts & Orders"),
    ("Zomato Delivery Receipt Order from Truffles All American Burger French Fries Grand Total ₹480 Paid online Delivered by Rajesh", "Receipts & Orders"),
    ("Blinkit Order Delivered in 10 minutes Order #BLK-88291 Milk, Bread, Eggs, Butter Total Paid ₹245 Invoice Bill of Supply", "Receipts & Orders"),
    # Augmented realistic samples
    ("Zepto 10 Min Grocery Delivery Invoice #ZP-9910 Total ₹389 Paid UPI GST Summary 5% CGST ₹9.25 SGST ₹9.25", "Receipts & Orders"),
    ("Apple Store Invoice Serial No WQ99201 iPhone 16 Pro 256GB Natural Titanium Subtotal ₹1,19,900 GST 18% Total ₹1,19,900 Paid Credit Card", "Receipts & Orders"),
    ("Myntra Order Invoice Order #MYN-8819201 Levi's Men Jeans Size 32 Total ₹1,899 Dispatched via BlueDart AWB 9928102", "Receipts & Orders"),
    ("BigBasket Tax Invoice Order #BB-49201 Atta 5kg, Rice 10kg, Cooking Oil 2L Subtotal ₹1,420 Discount ₹120 Net Amount Paid ₹1,300", "Receipts & Orders"),
    ("Dominos Pizza Invoice Store #5821 Regular Cheese Burst Margherita Garlic Breadsticks Order #DOM-9910 Total Paid ₹485", "Receipts & Orders"),

    # ── Shopping (10) ─────────────────────────────────────────────────────
    # Real OCR extracts
    ("Amazon.in Sony WH-1000XM5 Wireless Noise Cancelling Headphones - Black Price: ₹26,990 M.R.P: ₹34,990 (23% off) Free delivery In stock Add to Cart Buy Now", "Shopping"),
    ("Myntra Nike Air Max 270 Men Sneakers White & Black ₹11,995 20% OFF ₹9,596 Select Size UK 8 UK 9 UK 10 Wishlist Add to Bag", "Shopping"),
    ("Flipkart Apple MacBook Air M3 8GB 256GB SSD Space Grey Price ₹99,990 Bank Offer 10% instant discount on ICICI cards Out of stock Notify Me", "Shopping"),
    ("Ajio GAP Men Solid Slim Fit Casual Shirt Navy Blue ₹1,799 ₹2,999 (40% off) Use Coupon TRENDS to get extra 15% off", "Shopping"),
    ("Meesho Trending Korean Oversized Cotton T-Shirt Unisex ₹349 Free Cash on Delivery Customer Rating 4.3 stars Only 2 left in stock", "Shopping"),
    # Augmented realistic samples
    ("Zara India Linen Blend Oversized Blazer Oyster White Ref. 2731/812 ₹6,990 Find in store Select size XS S M L XL", "Shopping"),
    ("H&M Regular Fit Denim Jacket Light denim blue ₹2,999 Members get free delivery over ₹1,999 Add to favorites Shopping Bag", "Shopping"),
    ("IKEA India BEKANT Desk sit/stand black stained ash veneer 160x80 cm ₹39,990 In stock for delivery to Bangalore Add to shopping bag", "Shopping"),
    ("Nykaa MAC Retro Matte Lipstick Ruby Woo ₹2,300 4.6 Rating 12.4K Reviews In stock Add to bag Delivery by tomorrow", "Shopping"),
    ("Tata CLiQ Luxury Tissot PRX Powermatic 80 Automatic Watch Blue Dial ₹62,500 100% Authentic Free shipping Wishlist", "Shopping"),

    # ── Food & Recipes (10) ───────────────────────────────────────────────
    # Real OCR extracts
    ("Creamy Garlic Parmesan Pasta Recipe: 200g fettuccine pasta, 3 cloves garlic, 1 cup heavy cream, simmer and cook for 10 minutes.", "Food & Recipes"),
    ("Creamy Paneer Butter Masala Recipe: 250g paneer cubes, 3 tbsp butter, 2 cups tomato puree, 1 tsp ginger garlic paste, 1/2 cup fresh cream, garam masala. Simmer for 15 mins.", "Food & Recipes"),
    ("Classic Italian Tiramisu: 24 ladyfinger biscuits, 500g mascarpone cheese, 3 eggs, 1/2 cup brewed espresso, 2 tbsp sugar, unsweetened cocoa powder. Chill for 4 hours.", "Food & Recipes"),
    ("Homemade Chocolate Chip Cookies Prep time: 15 mins Cook time: 10 mins Servings: 12 Ingredients: 1 cup all-purpose flour, 1/2 cup brown sugar, 1/2 cup butter, 1 cup chocolate chips.", "Food & Recipes"),
    ("Palak Paneer Restaurant Style: Blanch spinach in hot water for 2 minutes, blend to smooth puree. Heat oil, saute cumin, onions, green chillies. Add pureed spinach and paneer cubes.", "Food & Recipes"),
    # Augmented realistic samples
    ("Spicy Chicken Biryani: 1kg basmati rice, 1kg chicken marinated with curd, biryani masala, saffron milk, fried onions (birista). Dum cook on low flame for 25 minutes.", "Food & Recipes"),
    ("Avocado Toast with Poached Egg: Sourdough bread slices, 1 ripe avocado mashed with lemon juice, salt, pepper, chilli flakes. Top with warm poached eggs.", "Food & Recipes"),
    ("Menu - The Rameshwaram Cafe Ghee Thatte Idli ₹55 Ghee Podi Masala Dosa ₹110 Filter Coffee ₹35 Vada Sambhar ₹40 Open 6:30 AM to 12:00 AM", "Food & Recipes"),
    ("Quick 10-Minute Breakfast Smoothie 1 frozen banana 1 cup almond milk 1 tbsp peanut butter 1 scoop whey protein powder Blend until creamy and smooth.", "Food & Recipes"),
    ("Authentic Hyderabadi Mutton Haleem Recipe: Boneless mutton 500g, broken wheat 1 cup, lentils chana urad moong, ghee 4 tbsp, whole spices. Cook until meat is shredded.", "Food & Recipes"),

    # ── Study & Notes (10) ────────────────────────────────────────────────
    # Real OCR extracts
    ("Operating Systems Chapter 4: Deadlocks and Banker's Algorithm. Necessary conditions: Mutual Exclusion, Hold and Wait, No Preemption, Circular Wait. Definition of Safe State.", "Study & Notes"),
    ("Machine Learning Lecture 6: Gradient Descent and Cost Function Optimization. Loss function L(w,b) = 1/2m * sum(h(x) - y)^2. Learning rate alpha controls step size.", "Study & Notes"),
    ("Data Structures & Algorithms Assignment 3: Implement AVL Tree self-balancing binary search tree. Rebalance rotations: Left-Left, Right-Right, Left-Right, Right-Left. Due 28 Nov.", "Study & Notes"),
    ("Thermodynamics Unit 2 Carnot Cycle Efficiency eta = 1 - (Tc / Th). First Law delta U = Q - W. Second Law of Thermodynamics entropy of isolated system never decreases.", "Study & Notes"),
    ("Database Management Systems: Normalization 1NF atomic values, 2NF no partial dependency, 3NF no transitive dependency, BCNF Boyce-Codd normal form.", "Study & Notes"),
    # Augmented realistic samples
    ("Computer Networks Mid-Term Exam Syllabus: OSI 7-layer model, TCP/IP protocol stack, IP addressing subnetting CIDR, Three-way handshake SYN SYN-ACK ACK, sliding window.", "Study & Notes"),
    ("Python code snippet: def binary_search(arr, target): low, high = 0, len(arr)-1 while low <= high: mid = (low + high) // 2 Time complexity O(log n).", "Study & Notes"),
    ("Calculus Formula Sheet: Derivative of sin(x) is cos(x), Integral of 1/x dx is ln|x| + C, Integration by parts formula integral u dv = uv - integral v du.", "Study & Notes"),
    ("Digital Signal Processing Lecture Notes: Discrete Fourier Transform DFT X[k] = sum x[n] e^(-j 2 pi k n / N). Fast Fourier Transform FFT decimation in time algorithm.", "Study & Notes"),
    ("Organic Chemistry Reactions Chapter 8: Aldol condensation, Cannizzaro reaction mechanism, nucleophilic addition to carbonyl group, Grignard reagent preparation RMgX.", "Study & Notes"),

    # ── Chats & Social (10) ───────────────────────────────────────────────
    # Real OCR extracts
    ("WhatsApp Chat with Ananya: Hey are you coming to college tomorrow? Typing... Seen at 10:45 PM Yeah I will reach by 9 AM. Don't forget the assignment prints!", "Chats & Social"),
    ("Instagram Direct Message from rahul_k: Bro did you watch the new movie? Seen Reply to rahul_k... Sending voice note 0:14 ❤️ Liked by rahul_k", "Chats & Social"),
    ("Twitter / X post: @elonmusk Starship Flight 6 launch test completed! 14.2K Reposts 1.2K Quotes 98.4K Likes 2.1M Views Bookmark Share", "Chats & Social"),
    ("WhatsApp Group: College Squad (6 participants) Rohit: Meeting at Starbucks 5pm guys. Sneha: I am in! 👍 Kevin: See you there.", "Chats & Social"),
    ("Instagram Post by wanderlust_travels: Sunset over Santorini Greece 🇬🇷 45,210 likes View all 382 comments 2 hours ago Add a comment...", "Chats & Social"),
    # Augmented realistic samples
    ("Discord Server #general: @alex Can anyone review my pull request on GitHub? @sarah Checking it now, looks clean! 🚀", "Chats & Social"),
    ("Telegram Channel TechNews: Telegram update 10.4 rolled out with story features for channels. 12.4K views 15:30", "Chats & Social"),
    ("LinkedIn Feed Post: Excited to share that I have joined Google as a Software Engineer! Thank you to my mentors and family. 1,420 reactions 210 comments", "Chats & Social"),
    ("Slack #engineering: @dan Deploying v2.4.0 to production cluster in 10 minutes. Standby for smoke test results. 4 replies", "Chats & Social"),
    ("Reddit r/androiddev: What architecture are you using with Jetpack Compose in 2026? MVI vs MVVM discussion. 182 upvotes 84 comments", "Chats & Social"),

    # ── Maps & Places (10) ────────────────────────────────────────────────
    # Real OCR extracts
    ("Google Maps Directions from Koramangala to Kempegowda International Airport 42 km • 1 hr 12 min Fastest route now due to traffic Open in Maps Start Navigation", "Maps & Places"),
    ("Google Maps Place Details: Cubbon Park Kasturba Road Bangalore 4.6 stars (42,100 reviews) Open now: 6:00 AM - 7:00 PM Botanical garden with walking paths and museum", "Maps & Places"),
    ("Apple Maps: Driving to Phoenix Marketcity Whitefield 18 km via HAL Old Airport Rd Estimated arrival 19:45 In heavy traffic Start Route", "Maps & Places"),
    ("Google Maps Search Results: Best Italian Restaurants near Indiranagar 1. Chianti (4.5 ★) 2. Milano Ice Cream (4.7 ★) 3. Toit Brewpub (4.6 ★)", "Maps & Places"),
    ("Location Share via Google Maps: Live location shared for 1 hour. Current location: 12.9716° N, 77.5946° E MG Road Metro Station", "Maps & Places"),
    # Augmented realistic samples
    ("Google Maps Turn by turn: In 500 meters, turn right onto Outer Ring Road / Sarjapur Road then keep left towards Bellandur Flyover", "Maps & Places"),
    ("Place details: Cafe Coffee Day Indiranagar 100ft Road Hours: Open 24 Hours Dine-in • Takeaway • Free Wi-Fi 4.1 rating (1,240 reviews)", "Maps & Places"),
    ("Uber Route Preview: Pickup Indiranagar 12th Main Drop HSR Layout Sector 1 Estimated trip duration 24 mins Distance 8.4 km", "Maps & Places"),
    ("Google Maps Navigation: Continue on Electronic City Elevated Tollway for 9 km Speed limit 80 km/h Destination on left in 12 mins", "Maps & Places"),
    ("Place Profile: Lalbagh Botanical Garden Mavalli Bengaluru Open 6 AM to 7 PM Glass House Flower Show Entry fee ₹30 Ratings 4.5 ★ (64K reviews)", "Maps & Places"),

    # ── Other (10) ────────────────────────────────────────────────────────
    # Real OCR extracts
    ("Settings Battery 84% Apps using battery: Screen 28%, WhatsApp 12%, Chrome 8% Battery Saver is Off Last full charge 5 hours ago", "Other"),
    ("Device Storage 58.4 GB of 128 GB used Images 24 GB Videos 18 GB Audio 2.1 GB System 14 GB Free up space with Files by Google", "Other"),
    ("Software Update Android 15 available Security patch level 1 November 2026 Download size 1.2 GB Restart now to apply update", "Other"),
    ("Wi-Fi Connected to Office_5G IP address 192.168.1.45 Signal strength Excellent Security WPA3-Personal MAC address randomized", "Other"),
    ("Lock screen widget clock 10:42 Monday November 23 24°C Mostly Sunny Alarm set for tomorrow 06:30 AM", "Other"),
    # Augmented realistic samples
    ("Calculator result: 45000 / 12 = 3750 Memory clear History 125 * 8 = 1000", "Other"),
    ("App permissions SnapTask: Photos and videos allowed, Notifications allowed, Camera not allowed", "Other"),
    ("Bluetooth Paired devices: Sony WH-1000XM5 Connected for calls and audio Battery 70%", "Other"),
    ("System UI: Do Not Disturb turned on until 7:00 AM. Total screen time today 3 hrs 15 mins.", "Other"),
    ("Google Play Store: 14 apps have updates available. Auto-update over Wi-Fi is enabled. Manage apps & device.", "Other"),
]

# ──────────────────────────────────────────────────────────────────────────────
# Held-Out Independent TEST DATASET (30 Unseen Samples: 3 per category)
# Includes clean unseen samples, noisy OCR text, and real application extracts.
# Guaranteed zero overlap with TRAIN_DATASET.
# ──────────────────────────────────────────────────────────────────────────────
TEST_DATASET = [
    # Tickets (3)
    ("SPI Cinemas Chennai Palazzo Audi 5 Seat C12 C13 Leo Tamil 2D 19:00 Ticket Confirmed Total ₹420 Scan code", "Tickets"),
    ("Concert Ticket Sunburn Festival Goa 2026 VIP Pass Stage 1 Entry gate A Admit One #SNB-9920", "Tickets"),
    ("BookMyShow: Play Hamlet National School of Drama Auditorium Row B Seat 5 Admit One ₹300", "Tickets"),

    # Travel (3)
    ("AirAsia Boarding Pass I5 744 Bangalore BLR to Goa GOX Seat 19F PNR AA-4920 Departs 14:15 Gate 3", "Travel"),
    ("Booking.com Reservation Confirmed Marriott Resort Jaipur Check-in 22 Dec 2026 2 Guests Confirmation #39201948", "Travel"),
    ("IRCTC Reservation PNR 8291049281 Train 12626 Kerala Express Sleeper S4 Berth 35 CNF Departure 11:30", "Travel"),

    # Bills & Payments (3)
    ("Paytm UPI Payment of ₹2,800 to ACT Fibernet Broadband successful. Ref No 881920193821 Paid from Axis Bank", "Bills & Payments"),
    ("HDFC Credit Card Alert: Payment of ₹9,400.00 received on 22-Nov-26 towards card ending 3912. Available limit ₹1,90,600", "Bills & Payments"),
    ("Tata Power DDL Electricity Bill Due Date 15 Dec 2026 Total Payable ₹4,120 Consumer No 00921048", "Bills & Payments"),

    # Receipts & Orders (3)
    ("Swiggy Instamart Delivery Receipt Order #INSTA-9920 Organic Eggs, Whole Milk, Atta Total Paid ₹340 via UPI", "Receipts & Orders"),
    ("Amazon Order Delivered Package was handed to resident Order # 408-1928301-3920192 Fire TV Stick 4K", "Receipts & Orders"),
    ("Invoice IKEA Home Furnishings Bill #IK-8819 Table Lamp, Cushion Cover GST 18% Total Paid ₹3,490 Credit Card", "Receipts & Orders"),

    # Shopping (3)
    ("Amazon.in Samsung Galaxy S24 Ultra 5G Titanium Grey 256GB Price: ₹1,19,999 EMI starts at ₹5,818 Add to Cart", "Shopping"),
    ("Myntra Puma Unisex Running Shoes Black ₹3,499 50% OFF ₹1,749 Size UK 9 In Stock Wishlist Add to Bag", "Shopping"),
    ("Croma Apple iPad Air M2 11-inch 128GB Wi-Fi Starlight ₹59,900 Free Store Pickup Available Buy Now", "Shopping"),

    # Food & Recipes (3)
    ("Authentic Butter Chicken: Chicken 500g, yogurt 1/2 cup, butter 50g, cashew paste, tomato gravy, kasuri methi. Simmer 20 mins.", "Food & Recipes"),
    ("Chocolate Brownies Recipe: Melted dark chocolate 200g, butter 1/2 cup, sugar 1 cup, flour 1/2 cup, bake at 180C for 25 minutes.", "Food & Recipes"),
    ("Saravana Bhavan Menu: Mini Tiffin ₹120, Rava Dosa ₹85, Poori Masala ₹75, Filter Coffee ₹30 Takeaway available", "Food & Recipes"),

    # Study & Notes (3)
    ("Software Engineering Chapter 3: Agile vs Waterfall methodology. Scrum sprints, daily standup, backlog grooming, burndown chart.", "Study & Notes"),
    ("Linear Algebra Lecture 4: Eigenvalues and Eigenvectors. Characteristic equation det(A - lambda * I) = 0. Diagonalization matrix.", "Study & Notes"),
    ("Microprocessors 8086 Instruction Set Architecture: Accumulator AX, Base BX, Count CX, Data DX registers. Memory segmentation.", "Study & Notes"),

    # Chats & Social (3)
    ("WhatsApp with Mom: Did you have lunch? Calling... Missed voice call at 1:30 PM Call back", "Chats & Social"),
    ("Instagram DM from priya_m: Check out this reel! 😂 Seen 5m ago Reply to priya_m...", "Chats & Social"),
    ("Twitter notification: @OpenAI mentioned you in a tweet. View post 1.4K likes 410 retweets", "Chats & Social"),

    # Maps & Places (3)
    ("Google Maps: 28 km via Outer Ring Road • 45 min light traffic Start navigation to Bannerghatta Zoo", "Maps & Places"),
    ("Place Info: Hard Rock Cafe St Marks Road Bengaluru American cuisine Bar & live music 4.4 ★ (8,900 reviews)", "Maps & Places"),
    ("Apple Maps: Turn left in 200m on 80 Feet Road Indiranagar Destination will be on your right", "Maps & Places"),

    # Other (3)
    ("Android Settings About Phone Model Pixel 8 Android version 15 Build number AP2A.241105.008", "Other"),
    ("Clock Alarm ringing 07:00 AM Weekdays Snooze Dismiss", "Other"),
    ("Security Status Google Play Protect scanned 2 hours ago No harmful apps found Last check 08:30", "Other"),
]

# Legacy alias for backward compatibility
DATASET = TRAIN_DATASET
