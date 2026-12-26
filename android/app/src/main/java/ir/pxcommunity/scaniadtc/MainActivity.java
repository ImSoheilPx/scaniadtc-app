package ir.pxcommunity.scaniadtc;

import android.os.Bundle;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        registerPlugin(ScaniaDevice.class);
        super.onCreate(savedInstanceState);
    }
}
