package com.kartik.cashback.domain.classify

import com.kartik.cashback.domain.model.Categories as C

/**
 * Priority: user override (exact merchantNorm) -> built-in keyword table -> OTHER.
 * The SMS has no MCC, so the bank's MCC exclusions are approximated through these categories.
 */
class CategoryClassifier(
    private val keywords: List<Pair<String, String>> = DEFAULT_KEYWORDS,
) {
    fun classify(merchantNorm: String, userOverrides: Map<String, String> = emptyMap()): String {
        userOverrides[merchantNorm]?.let { return it }
        for ((keyword, category) in keywords) {
            if (merchantNorm.contains(keyword)) return category
        }
        return C.OTHER
    }

    companion object {
        /** Ordered: the first match wins, so specific entries come before generic ones. */
        val DEFAULT_KEYWORDS: List<Pair<String, String>> = listOf(
            // Grocery before food delivery so "SWIGGY GROCERY" / "SWIGGY INSTAMART" are grocery.
            "SWIGGY GROCERY" to C.GROCERY,
            "INSTAMART" to C.GROCERY,
            "ZEPTO" to C.GROCERY,
            "BLINKIT" to C.GROCERY,
            "INNOVATIVE RETAIL" to C.GROCERY,
            "BIGBASKET" to C.GROCERY,
            "DMART" to C.GROCERY,
            "AVENUE SUPERMARTS" to C.GROCERY,
            "RELIANCE FRESH" to C.GROCERY,
            "NATURES BASKET" to C.GROCERY,
            "GROCER" to C.GROCERY,
            "SUPERMARKET" to C.GROCERY,
            "SWIGGY" to C.FOOD_DELIVERY,
            "ZOMATO" to C.FOOD_DELIVERY,
            "EATSURE" to C.FOOD_DELIVERY,
            "DOMINOS" to C.DINING,
            "MCDONALD" to C.DINING,
            "MC DONALD" to C.DINING,
            "KFC" to C.DINING,
            "STARBUCKS" to C.DINING,
            "PIZZA" to C.DINING,
            "RESTAURANT" to C.DINING,
            "CAFE" to C.DINING,
            "DINEOUT" to C.DINING,
            // Excluded or special categories
            "PETROL" to C.FUEL,
            "HPCL" to C.FUEL,
            "BPCL" to C.FUEL,
            "IOCL" to C.FUEL,
            "INDIAN OIL" to C.FUEL,
            "SHELL" to C.FUEL,
            "FASTAG" to C.TOLLS,
            "TOLL" to C.TOLLS,
            "PAYTM WALLET" to C.WALLET_LOAD,
            "MOBIKWIK" to C.WALLET_LOAD,
            "FREECHARGE" to C.WALLET_LOAD,
            "AMAZON PAY BALANCE" to C.WALLET_LOAD,
            "NOBROKER" to C.RENT,
            "CRED RENT" to C.RENT,
            "RENT" to C.RENT,
            "INSURANCE" to C.INSURANCE,
            "LIC " to C.INSURANCE,
            "POLICYBAZAAR" to C.INSURANCE,
            "HOSPITAL" to C.HOSPITAL,
            "APOLLO" to C.HOSPITAL,
            "TANISHQ" to C.JEWELLERY,
            "JEWEL" to C.JEWELLERY,
            "CARATLANE" to C.JEWELLERY,
            "DREAM11" to C.GAMBLING,
            "CASINO" to C.GAMBLING,
            "DONATION" to C.CHARITY,
            "GOVT" to C.GOVT_TAX,
            "INCOME TAX" to C.GOVT_TAX,
            "GST" to C.GOVT_TAX,
            "SCHOOL" to C.EDUCATION,
            "COLLEGE" to C.EDUCATION,
            "UNIVERSITY" to C.EDUCATION,
            "METRO" to C.LOCAL_TRANSIT,
            // Utilities and telecom
            "ELECTRICITY" to C.UTILITIES,
            "BESCOM" to C.UTILITIES,
            "TATA POWER" to C.UTILITIES,
            "ADANI ELECTRICITY" to C.UTILITIES,
            "GAS" to C.UTILITIES,
            "WATER" to C.UTILITIES,
            "BROADBAND" to C.UTILITIES,
            "AIRTEL" to C.TELECOM,
            "JIO" to C.TELECOM,
            "VODAFONE" to C.TELECOM,
            // Travel and mobility
            "UBER" to C.CAB,
            "OLA" to C.CAB,
            "RAPIDO" to C.CAB,
            "MAKEMYTRIP" to C.TRAVEL,
            "IRCTC" to C.TRAVEL,
            "REDBUS" to C.TRAVEL,
            "INDIGO" to C.FLIGHTS,
            "AIR INDIA" to C.FLIGHTS,
            "BOOKING COM" to C.HOTELS,
            "OYO" to C.HOTELS,
            // Entertainment and shopping
            "NETFLIX" to C.ENTERTAINMENT,
            "SPOTIFY" to C.ENTERTAINMENT,
            "BOOKMYSHOW" to C.ENTERTAINMENT,
            "AMAZON" to C.SHOPPING_ONLINE,
            "FLIPKART" to C.SHOPPING_ONLINE,
            "MYNTRA" to C.SHOPPING_ONLINE,
            "AJIO" to C.SHOPPING_ONLINE,
            "NYKAA" to C.SHOPPING_ONLINE,
        )
    }
}
