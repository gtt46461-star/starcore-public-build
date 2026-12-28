package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.ManualStart35Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.SQLiteMode;

@RunWith(RobolectricTestRunner.class)
@Config(sdk={27,34})
@SQLiteMode(SQLiteMode.Mode.NATIVE)
public final class ManualStart35Host extends ManualStart35Test {}
