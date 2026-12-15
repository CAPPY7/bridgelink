package app.bridgelink.android;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionManager;
import android.os.Bundle;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import app.bridgelink.android.protocol.AskWords;

/**
 * The Mac asked to see the screen or the camera. The phone must tap Allow.
 * Screen share uses Android's own dialog. The camera gets a plain Allow / Don't allow dialog here,
 * so the camera never turns on just because the Mac asked. A no is sent back to the Mac.
 */
public class ConsentActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if ("cam".equals(getIntent().getStringExtra("kind"))) {
            askCamera();
            return;
        }
        MediaProjectionManager manager = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        startActivityForResult(manager.createScreenCaptureIntent(), 7);
    }

    private void askCamera() {
        new AlertDialog.Builder(this)
                .setTitle(AskWords.title("cam"))
                .setMessage("The Mac will show what this camera sees. You can stop it any time from the BridgeLink notification.")
                .setPositiveButton("Allow", (dialog, which) -> {
                    if (needsCamera()) {
                        requestPermissions(new String[]{Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO}, 8);
                        return;
                    }
                    startCamera();
                })
                .setNegativeButton("Don't allow", (dialog, which) -> deny("cam"))
                .setOnCancelListener(dialog -> deny("cam"))
                .show();
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request == 7 && result == RESULT_OK && data != null) {
            Intent service = new Intent(this, MirrorService.class);
            service.putExtra("code", result);
            service.putExtra("data", data);
            service.putExtra("quality", getIntent().getStringExtra("quality"));
            ContextCompat.startForegroundService(this, service);
            finish();
            return;
        }
        if (request == 7) {
            deny("mirror");
            return;
        }
        finish();
    }

    @Override
    public void onRequestPermissionsResult(int request, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(request, permissions, results);
        if (request == 8 && !needsCamera()) startCamera();
        else deny("cam");
    }

    private boolean needsCamera() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED;
    }

    /** Tell the Mac you said no, through the same service path every other send uses. */
    void deny(String kind) {
        Intent no = new Intent(this, LinkService.class);
        no.setAction(LinkService.ACTION_SEND);
        no.putExtra(LinkService.EXTRA_KIND, "ask_no");
        no.putExtra(LinkService.EXTRA_BODY, kind);
        LinkService.post(this, no);
        finish();
    }

    private void startCamera() {
        Intent service = new Intent(this, CamService.class);
        service.putExtra("facing", getIntent().getStringExtra("facing"));
        service.putExtra("zoom", getIntent().getIntExtra("zoom", 1));
        service.putExtra("flash", getIntent().getBooleanExtra("flash", false));
        service.putExtra("mic", getIntent().getBooleanExtra("mic", false));
        ContextCompat.startForegroundService(this, service);
        finish();
    }
}
