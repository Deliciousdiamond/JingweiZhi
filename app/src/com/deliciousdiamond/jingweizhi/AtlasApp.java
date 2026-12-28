package com.deliciousdiamond.jingweizhi;

import android.app.Application;

import com.deliciousdiamond.jingweizhi.data.AtlasRepository;
import com.deliciousdiamond.jingweizhi.data.OfflineCountries;
import com.deliciousdiamond.jingweizhi.util.Diag;

/** Application entry point: preload the offline dataset and repository. */
public final class AtlasApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Diag.init(this);
        OfflineCountries.ensure(this);
        AtlasRepository.get(this);
    }
}
