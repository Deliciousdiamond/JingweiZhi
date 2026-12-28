package com.deliciousdiamond.jingweizhi.data;

import java.util.ArrayList;
import java.util.List;

/** A compact offline country record parsed from assets/countries.json. */
public final class CountryInfo {
    public String code = "";
    public String name = "";
    public String official = "";
    public String nameEn = "";
    public String officialEn = "";
    public String capital = "";
    public String continentCode = "";
    public String continent = "";
    public String subregion = "";
    public String currency = "";
    public String currencyCode = "";
    public String currencySymbol = "";
    public String callingCode = "";
    public String iso3 = "";
    public String flag = "";
    /** Empty for a country; "sar" for Hong Kong/Macao; "tw" for Taiwan. */
    public String kind = "";
    public final List<String> languages = new ArrayList<>();
    public long population = 0;
    public int populationYear = 0;
    public double area = 0;
    public boolean hasPopulation = false;
    public boolean hasArea = false;
}
