package br.com.ganchohidraulico.controle;

import android.Manifest;
import android.app.Activity;
import android.bluetooth.*;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.widget.*;
import android.content.res.ColorStateList;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int BG=0xff101820, PANEL=0xff1a2834, BLUE=0xff215e9a, RED=0xffb62938,
        GREEN=0xff74dfa6, YELLOW=0xffffcc68, TEXT=0xffeef5fb, MUTED=0xffacbfce;
    private MotorController control;
    private LinearLayout root, body, wifiFields, btFields;
    private TextView badge, destination, feedback, lastReply, velocity, readings, btName;
    private EditText ip, port;
    private Button wifiTab, btTab, connect, paired;
    private final ArrayList<Button> directions = new ArrayList<>();
    private SeekBar slider;
    private boolean bluetooth;
    private BluetoothDevice device;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        control = new MotorController(this::render);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        root = column();
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(BG);
        root.setFocusableInTouchMode(true);
        setContentView(root);
        int width = Math.min(getResources().getDisplayMetrics().widthPixels, dp(640));
        LinearLayout page = column();
        page.setPadding(dp(14),dp(8),dp(14),dp(8));
        root.addView(page,width,-1);
        TextView title = label(page,"Controle do Gancho Hidráulico",22,TEXT);
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        badge = label(page,"",15,MUTED);
        ScrollView scroll = new ScrollView(this);
        page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        body = column();
        scroll.addView(body);
        LinearLayout motion = card("Movimento");
        label(motion,"Mantenha pressionado para mover. Solte para parar.",14,MUTED);
        LinearLayout r = row(motion);
        direction(r,"↑   SUBIR",MotorController.Direction.SUBIR);
        direction(r,"↓   DESCER",MotorController.Direction.DESCER);
        r = row(motion);
        direction(r,"↔   ABRIR",MotorController.Direction.ABRIR);
        direction(r,"→←   FECHAR",MotorController.Direction.FECHAR);

        LinearLayout speedBox = card("Velocidade");
        velocity = label(speedBox,"",18,TEXT);
        slider = new SeekBar(this);
        slider.setContentDescription("Velocidade selecionada");
        slider.setMax(255);
        slider.setProgress(control.speed);
        speedBox.addView(slider,-1,dp(42));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar s,int v,boolean user) {
                control.speed=SafetyManager.speed(v);
                velocity.setText(control.speed + " / 255");
            }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        r = row(speedBox);
        for(int percent : new int[]{25,50,75,100}) {
            Button b = button(r,percent+"%",0xff30465a,48);
            b.setOnClickListener(v -> slider.setProgress(Math.round(255*percent/100f)));
        }

        LinearLayout connection = card("Conexão");
        r = row(connection);
        wifiTab=button(r,"Wi-Fi",BLUE,48);
        btTab=button(r,"Bluetooth",BLUE,48);
        wifiTab.setOnClickListener(v -> select(false));
        btTab.setOnClickListener(v -> select(true));
        wifiFields=column(); connection.addView(wifiFields);
        ip=field(wifiFields,"Endereço IP do ESP32",getPreferences(0).getString("ip","192.168.4.1"),false);
        port=field(wifiFields,"Porta HTTP",getPreferences(0).getString("port","80"),true);
        btFields=column(); connection.addView(btFields);
        btName=label(btFields,"",15,TEXT);
        paired=button(row(btFields),"Selecionar dispositivo pareado",0xff30465a,48);
        paired.setOnClickListener(v -> choosePaired());
        destination=label(connection,"",14,MUTED);
        connect=button(row(connection),"Testar conexão",BLUE,52);
        connect.setOnClickListener(v -> toggle());
        LinearLayout telemetry=card("Motores");
        readings=label(telemetry,"",16,TEXT);
        lastReply=label(telemetry,"",14,MUTED);
        feedback=label(page,"",14,YELLOW);
        feedback.setMaxLines(3);
        label(page,"Atenção · este aplicativo controla motores reais.",13,YELLOW);
        Button stop=button(row(page),"PARADA DE EMERGÊNCIA",RED,64);
        stop.setTextSize(18);
        stop.setOnTouchListener((v,e) -> {
            if (e.getActionMasked()==MotionEvent.ACTION_DOWN) emergency();
            return false;
        });
        stop.setOnClickListener(v -> emergency());
        render();
    }

    private void emergency() {
        if (control.state()==MotorController.State.CONNECTING) control.disconnect();
        else control.stop();
    }
    private void select(boolean bt) { bluetooth=bt; render(); }
    private void toggle() {
        if (control.state()!=MotorController.State.OFF) { control.disconnect(); return; }
        try {
            if (bluetooth) {
                if (device==null) { choosePaired(); return; }
                control.connect(new BluetoothLink(device));
            } else {
                String host=ip.getText().toString(), p=port.getText().toString().trim();
                WifiLink session=new WifiLink(host,p);
                getPreferences(0).edit().putString("ip",host).putString("port",p).apply();
                ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(ip.getWindowToken(),0);
                root.requestFocus();
                control.connect(session);
            }
        } catch (RuntimeException e) { alert(e.getLocalizedMessage()); }
    }
    private void choosePaired() {
        if(Build.VERSION.SDK_INT>=31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.BLUETOOTH_CONNECT},41); return;
        }
        try {
            BluetoothAdapter a=((BluetoothManager)getSystemService(BLUETOOTH_SERVICE)).getAdapter();
            if(a==null || !a.isEnabled()) { alert("Ative o Bluetooth nas configurações do Android."); return; }
            ArrayList<BluetoothDevice> devices=new ArrayList<>(a.getBondedDevices());
            Collections.sort(devices,(first,second) -> Boolean.compare(
                !"ESP32-Garra".equals(first.getName()), !"ESP32-Garra".equals(second.getName())));
            if(devices.isEmpty()) { alert("Pareie o ESP32-Garra nas configurações Bluetooth do Android."); return; }
            String[] names=new String[devices.size()];
            for(int i=0;i<names.length;i++) names[i]=devices.get(i).getName()+"\n"+devices.get(i).getAddress();
            new android.app.AlertDialog.Builder(this).setTitle("Dispositivos pareados").setItems(names,(dialog,index)->{
                device=devices.get(index); render();
            }).setNegativeButton("Cancelar",null).show();
        } catch (RuntimeException e) { alert("Falha ao acessar os dispositivos Bluetooth."); }
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==41 && results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED) choosePaired();
        else alert("Permita o acesso a dispositivos próximos para usar o Bluetooth.");
    }
    private void alert(String text) { control.message=text; render(); }
    private void direction(LinearLayout row,String name,MotorController.Direction direction) {
        Button b=button(row,name,BLUE,64);
        directions.add(b);
        b.setOnTouchListener((v,e)->{
            switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                v.getParent().requestDisallowInterceptTouchEvent(true);
                control.press(direction);
                b.setPressed(control.moving()); break;
            case MotionEvent.ACTION_MOVE:
                if(e.getX()>=0 && e.getY()>=0 && e.getX()<v.getWidth() && e.getY()<v.getHeight()) break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if(control.moving()) control.stop();
                b.setPressed(false);
                v.getParent().requestDisallowInterceptTouchEvent(false); break;
            default: break;
            }
            return true;
        });
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        if (event.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN && control.moving()) {
            control.stop();
            for(Button b:directions) b.setPressed(false);
        }
        return super.dispatchTouchEvent(event);
    }
    @Override public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if(!focus && control!=null && control.moving()) control.stop();
    }
    @Override protected void onPause() { control.disconnect(); super.onPause(); }
    @Override protected void onDestroy() { control.destroy(); super.onDestroy(); }

    private void render() {
        MotorController.State state=control.state();
        boolean off=state==MotorController.State.OFF, ready=state==MotorController.State.READY;
        String mode=bluetooth?"Bluetooth":"Wi-Fi";
        badge.setText("●   "+(off?"Desconectado":ready?"Conectado":"Conectando")+"   ·   "+mode);
        badge.setTextColor(off?0xffff8994:ready?GREEN:YELLOW);
        for(Button b:directions) { b.setEnabled(control.enabled()); b.setAlpha(control.enabled()?1f:.48f); }
        wifiFields.setVisibility(bluetooth?View.GONE:View.VISIBLE);
        btFields.setVisibility(bluetooth?View.VISIBLE:View.GONE);
        wifiTab.setEnabled(off && bluetooth); btTab.setEnabled(off && !bluetooth);
        wifiTab.setAlpha(bluetooth?.5f:1f); btTab.setAlpha(bluetooth?1f:.5f);
        paired.setEnabled(off); ip.setEnabled(off); port.setEnabled(off);
        String selected="ESP32-Garra";
        try { if(device!=null) selected=device.getName()+" · "+device.getAddress(); }
        catch(SecurityException ignored) { device=null; }
        btName.setText(device==null?"Dispositivo padrão · ESP32-Garra":selected);
        destination.setText(bluetooth?"Bluetooth Classic · SPP":ready?"ESP32 · "+ip.getText()+" · porta "+port.getText():"Bluetooth padrão · ESP32-Garra");
        connect.setText(off?(bluetooth?"Conectar via Bluetooth":"Testar conexão"):ready?"Desconectar":"Cancelar conexão");
        velocity.setText(control.speed+" / 255");
        feedback.setText(control.message);
        feedback.setTextColor(control.message.startsWith("Parada confirmada")?GREEN:control.message.startsWith("Falha")?0xffff8994:YELLOW);
        StringBuilder lines=new StringBuilder(bluetooth?"Últimos comandos confirmados":"Velocidades informadas pelo ESP32");
        for(int i=0;i<4;i++) lines.append(i%2==0?"\n":"       ").append("Motor ").append(i+1).append("   ").append(control.motors==null?"—":control.motors.speeds[i]);
        readings.setText(lines);
        lastReply.setText("Última resposta\n"+control.reply);
    }
    private int dp(int n) { return Math.round(getResources().getDisplayMetrics().density*n); }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row(LinearLayout parent) { LinearLayout l=new LinearLayout(this); parent.addView(l,-1,-2); return l; }
    private GradientDrawable fill(int color) { GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(10)); return d; }
    private LinearLayout card(String heading) {
        LinearLayout box=column(); box.setPadding(dp(12),dp(8),dp(12),dp(8)); box.setBackground(fill(PANEL));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.topMargin=dp(8); body.addView(box,lp);
        label(box,heading,18,TEXT).setTypeface(Typeface.DEFAULT,Typeface.BOLD); return box;
    }
    private TextView label(LinearLayout p,String t,int size,int color) {
        TextView v=new TextView(this); v.setText(t); v.setTextSize(size); v.setTextColor(color);
        v.setPadding(0,dp(3),0,dp(3)); p.addView(v); return v;
    }
    private Button button(LinearLayout p,String text,int color,int height) {
        Button b=new Button(this); b.setText(text); b.setTextSize(15); b.setTextColor(TEXT); b.setAllCaps(false);
        b.setPadding(dp(2),0,dp(2),0);
        b.setBackground(new android.graphics.drawable.RippleDrawable(ColorStateList.valueOf(0x55ffffff),fill(color),null));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(height),1);
        lp.setMargins(dp(2),dp(3),dp(2),dp(3)); p.addView(b,lp); return b;
    }
    private EditText field(LinearLayout p,String hint,String value,boolean number) {
        TextView caption=label(p,hint,14,MUTED);
        EditText e=new EditText(this); e.setId(View.generateViewId()); caption.setLabelFor(e.getId());
        e.setSingleLine(true); e.setInputType(number?2:android.text.InputType.TYPE_CLASS_PHONE);
        e.setText(value); p.addView(e,-1,dp(48)); return e;
    }
}
