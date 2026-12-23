package com.justtrack.app.domain

import com.justtrack.app.data.local.TransactionType

/** The scenery on a trip's cover. Picked from the trip's name unless you choose one. */
enum class TripPlace(val label: String, private val words: String) {
    SNOW(
        "Mountains",
        "himachal,himachal pradesh,uttarakhand,jammu,kashmir,ladakh,leh,manali,kullu,kasol,tosh,parvati,kheerganga,shimla,kufri,narkanda,spiti,kaza,lahaul,kinnaur,sangla,chitkul," +
            "dharamshala,dharamsala,mcleodganj,mcleod ganj,triund,bir,bir billing,dalhousie,khajjiar,chamba,palampur,jibhi,tirthan,shoja,rohtang,solang,atal tunnel,chandratal,hampta,bhrigu,beas kund," +
            "srinagar,gulmarg,pahalgam,sonamarg,zanskar,nubra,pangong,kargil,auli,joshimath,chopta,tungnath,kedarnath,badrinath,gangotri,yamunotri,munsiyari,valley of flowers,kedarkantha,brahmatal,har ki dun," +
            "sikkim,gangtok,lachung,lachen,nathula,pelling,tawang,arunachal,ziro,himalaya,himalayas,himalayan,everest,annapurna,nepal,kathmandu,pokhara,bhutan,switzerland,swiss,alps,iceland,norway,finland,lapland," +
            "georgia,kazakhstan,almaty,patagonia,rockies,snow,ski,skiing,mountain,mountains,mount,mt,peak,summit,trek,trekking,expedition",
    ),
    BEACH(
        "Beach",
        "goa,beach,beaches,gokarna,pondicherry,pondy,puducherry,varkala,kovalam,andaman,andamans,havelock,neil island,port blair,lakshadweep,maldives,bali,phuket,krabi,koh samui,pattaya,thailand,vizag," +
            "visakhapatnam,kerala,alleppey,alappuzha,kochi,cochin,kumarakom,mauritius,seychelles,sri lanka,hawaii,mangalore,mangaluru,udupi,malpe,murudeshwar,karwar,dapoli,alibag,alibaug,tarkarli,ganpatipule,diu," +
            "daman,puri,digha,mahabalipuram,rameswaram,dhanushkodi,kanyakumari,vietnam,da nang,philippines,boracay,palawan,langkawi,santorini,mykonos,ibiza,miami,coast,coastal,island,islands,cruise,scuba,surf",
    ),
    HILLS(
        "Hills",
        "coorg,kodagu,madikeri,ooty,coonoor,kotagiri,munnar,kodaikanal,kodai,yercaud,valparai,wayanad,vagamon,thekkady,idukki,chikmagalur,chikkamagaluru,sakleshpur,sakleshpura,kudremukh,agumbe,nandi hills,skandagiri," +
            "araku,lambasingi,lonavala,khandala,mahabaleshwar,panchgani,matheran,igatpuri,bhandardara,malshej,darjeeling,kalimpong,mirik,meghalaya,shillong,cherrapunji,dawki,nagaland,kohima,dzukou,manipur,mizoram,assam," +
            "kaziranga,rishikesh,dehradun,mussoorie,landour,dhanaulti,nainital,mukteshwar,almora,ranikhet,kausani,lansdowne,corbett,bandipur,nagarhole,kabini,dandeli,ranthambore,kanha,pench,tadoba,gir,saputara,pachmarhi," +
            "mount abu,new zealand,scotland,hill,hills,ghat,ghats,valley,waterfall,waterfalls,forest,jungle,safari,wildlife,camp,camping,hike,hiking,farmstay",
    ),
    DESERT(
        "Desert",
        "rajasthan,jaisalmer,jaipur,jodhpur,udaipur,bikaner,pushkar,ajmer,chittorgarh,kumbhalgarh,mandawa,kutch,kachchh,rann,bhuj,gujarat,dubai,abu dhabi,uae,oman,muscat,qatar,doha,saudi,riyadh,egypt,cairo,morocco," +
            "marrakech,jordan,petra,namibia,arizona,las vegas,desert,dunes",
    ),
    OLD_TOWN(
        "Old town",
        "varanasi,banaras,benares,kashi,ayodhya,prayagraj,kumbh,mathura,vrindavan,agra,taj mahal,amritsar,golden temple,haridwar,hampi,badami,aihole,pattadakal,belur,halebidu,mysore,mysuru,srirangapatna,madurai," +
            "thanjavur,tanjore,kumbakonam,trichy,tiruchirappalli,kanchipuram,tiruvannamalai,tirupati,tirumala,srisailam,shirdi,nashik,trimbakeshwar,pandharpur,ajanta,ellora,aurangabad,khajuraho,orchha,gwalior,ujjain," +
            "omkareshwar,somnath,dwarka,bodh gaya,konark,bhubaneswar,sabarimala,guruvayur,dharmasthala,cambodia,angkor wat,siem reap,kyoto,rome,athens,istanbul,temple,temples,pilgrimage,yatra,heritage,fort,palace",
    ),
    CITY(
        "City",
        "mumbai,delhi,new delhi,gurgaon,gurugram,noida,bangalore,bengaluru,hyderabad,chennai,kolkata,pune,ahmedabad,surat,indore,lucknow,chandigarh,singapore,kuala lumpur,malaysia,hong kong,tokyo,osaka,japan,seoul," +
            "korea,shanghai,china,bangkok,london,paris,france,amsterdam,berlin,germany,munich,barcelona,spain,madrid,lisbon,milan,italy,vienna,prague,budapest,europe,new york,nyc,san francisco,los angeles,chicago," +
            "usa,america,toronto,canada,sydney,melbourne,australia,city,concert,conference,office,offsite,hackathon,shopping",
    ),
    ROAD("Road", "road trip,roadtrip,road,drive,bike trip,ride"),
    ;

    companion object {
        private val phrases = entries.flatMap { place -> place.words.split(',').map { it to place } }

        /** The place named last wins a tie in length, as in "Delhi to Manali"; a longer name beats a shorter one. */
        private fun find(text: String): TripPlace? {
            val said = " " + text.lowercase().split(Regex("""[^\p{L}\p{M}\p{N}]+""")).joinToString(" ") + " "
            return phrases.map { (word, place) -> Triple(said.lastIndexOf(" $word "), word, place) }
                .filter { it.first >= 0 }
                .maxWithOrNull(compareBy({ it.third != ROAD }, { it.second.count { c -> c == ' ' } }, { it.first }))?.third
        }

        /** [chosen] is the cover you picked, by its name here. */
        fun of(name: String, notes: String = "", chosen: String? = null): TripPlace =
            entries.firstOrNull { it.name == chosen } ?: find(name) ?: find(notes) ?: ROAD
    }
}

data class TripAward(val title: String, val winner: String, val amountMinor: Long? = null, val isBiggest: Boolean = false)

/** A few things worth laughing about once there's enough to go on. */
object TripAwards {
    fun of(trip: TripSummary, currency: String? = null): List<TripAward> {
        val spends = trip.transactions.filter { it.type == TransactionType.EXPENSE }
        if (spends.size < 4) return emptyList()
        return buildList {
            trip.biggestExpense?.let { add(TripAward("Biggest splurge", it.description.ifBlank { it.categoryName ?: "One big bill" }, if (currency == null) it.tripBillMinor else moneyIn(it.tripBillMinor, it.currency, currency), isBiggest = true)) }
            val days = trip.dailySpendBars.filter { it.second > 0L }
            if (days.size >= 2) {
                val top = days.maxBy { it.second }
                add(TripAward("Wildest day", "${top.first.day} ${top.first.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)}", top.second))
                val calm = days.minBy { it.second }
                if (calm.second < top.second) add(TripAward("Cheapest day", "${calm.first.day} ${calm.first.month.name.take(3).lowercase().replaceFirstChar(Char::uppercase)}", calm.second))
            }
            val payers = trip.group.people.filter { it.paidMinor > 0L }
            if (payers.size >= 2) payers.maxBy { it.paidMinor }.let { add(TripAward("The bank", if (it.name == TripGroup.YOU) "You" else it.name, it.paidMinor)) }
            spends.groupBy { it.categoryName ?: "Other" }.maxByOrNull { it.value.size }?.takeIf { it.value.size >= 3 }?.let { (name, all) ->
                add(TripAward("Couldn't stop", "$name, ${all.size} times"))
            }
        }
    }
}
