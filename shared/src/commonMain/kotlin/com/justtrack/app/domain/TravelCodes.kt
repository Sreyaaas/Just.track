package com.justtrack.app.domain

/** Airline and airport codes a ticket or boarding pass uses, to name them and to catch a misread code. */
object TravelCodes {
    val airlines: Map<String, String> = mapOf(
        "6E" to "IndiGo", "AI" to "Air India", "IX" to "Air India Express", "QP" to "Akasa Air", "SG" to "SpiceJet",
        "UK" to "Vistara", "I5" to "AIX Connect", "G8" to "Go First", "9I" to "Alliance Air", "S5" to "Star Air",
        "EK" to "Emirates", "QR" to "Qatar Airways", "EY" to "Etihad", "SQ" to "Singapore Airlines", "TR" to "Scoot",
        "LH" to "Lufthansa", "BA" to "British Airways", "AF" to "Air France", "KL" to "KLM", "TK" to "Turkish Airlines",
        "UL" to "SriLankan", "MH" to "Malaysia Airlines", "AK" to "AirAsia", "FZ" to "flydubai", "G9" to "Air Arabia",
        "WY" to "Oman Air", "GF" to "Gulf Air", "SV" to "Saudia", "TG" to "Thai Airways", "CX" to "Cathay Pacific",
        "VS" to "Virgin Atlantic", "UA" to "United", "AA" to "American", "DL" to "Delta", "AC" to "Air Canada",
        "QF" to "Qantas", "NH" to "ANA", "JL" to "Japan Airlines", "KE" to "Korean Air", "VN" to "Vietnam Airlines",
    )

    val airports: Map<String, String> = mapOf(
        "DEL" to "Delhi", "BOM" to "Mumbai", "BLR" to "Bengaluru", "MAA" to "Chennai", "HYD" to "Hyderabad", "CCU" to "Kolkata",
        "COK" to "Kochi", "AMD" to "Ahmedabad", "PNQ" to "Pune", "GOI" to "Goa", "GOX" to "Goa (Mopa)", "TRV" to "Thiruvananthapuram",
        "CCJ" to "Kozhikode", "CNN" to "Kannur", "IXE" to "Mangaluru", "MYQ" to "Mysuru", "HBX" to "Hubballi", "JAI" to "Jaipur",
        "LKO" to "Lucknow", "GAU" to "Guwahati", "PAT" to "Patna", "BBI" to "Bhubaneswar", "IXC" to "Chandigarh", "SXR" to "Srinagar",
        "IXJ" to "Jammu", "IXL" to "Leh", "ATQ" to "Amritsar", "VNS" to "Varanasi", "IDR" to "Indore", "BHO" to "Bhopal",
        "NAG" to "Nagpur", "RPR" to "Raipur", "VTZ" to "Visakhapatnam", "VGA" to "Vijayawada", "TIR" to "Tirupati", "IXM" to "Madurai",
        "TRZ" to "Tiruchirappalli", "CJB" to "Coimbatore", "IXZ" to "Port Blair", "IXB" to "Bagdogra", "DED" to "Dehradun",
        "UDR" to "Udaipur", "JDH" to "Jodhpur", "STV" to "Surat", "BDQ" to "Vadodara", "RAJ" to "Rajkot", "IXR" to "Ranchi",
        "IMF" to "Imphal", "AJL" to "Aizawl", "DIB" to "Dibrugarh", "IXA" to "Agartala", "GAY" to "Gaya", "IXU" to "Aurangabad",
        "NMI" to "Navi Mumbai", "HDO" to "Hindon", "AGR" to "Agra", "KNU" to "Kanpur", "DHM" to "Dharamshala", "KUU" to "Kullu",
        "DXB" to "Dubai", "AUH" to "Abu Dhabi", "SHJ" to "Sharjah", "DOH" to "Doha", "MCT" to "Muscat", "BAH" to "Bahrain",
        "KWI" to "Kuwait", "RUH" to "Riyadh", "JED" to "Jeddah", "SIN" to "Singapore", "KUL" to "Kuala Lumpur", "BKK" to "Bangkok",
        "DMK" to "Bangkok (Don Mueang)", "HKT" to "Phuket", "CMB" to "Colombo", "MLE" to "Malé", "KTM" to "Kathmandu", "DAC" to "Dhaka",
        "HKG" to "Hong Kong", "NRT" to "Tokyo (Narita)", "HND" to "Tokyo (Haneda)", "ICN" to "Seoul", "SYD" to "Sydney", "MEL" to "Melbourne",
        "LHR" to "London (Heathrow)", "LGW" to "London (Gatwick)", "CDG" to "Paris", "FRA" to "Frankfurt", "MUC" to "Munich", "AMS" to "Amsterdam",
        "ZRH" to "Zurich", "IST" to "Istanbul", "FCO" to "Rome", "JFK" to "New York (JFK)", "EWR" to "Newark", "SFO" to "San Francisco",
        "ORD" to "Chicago", "IAD" to "Washington", "YYZ" to "Toronto", "DPS" to "Bali", "SGN" to "Ho Chi Minh City", "HAN" to "Hanoi",
    )

    /** Cabin letters on a boarding pass. */
    fun cabin(letter: Char): String = when (letter.uppercaseChar()) {
        'F', 'A', 'P' -> "First"
        'J', 'C', 'D', 'I', 'Z', 'R' -> "Business"
        'W', 'E' -> "Premium economy"
        else -> "Economy"
    }
}
