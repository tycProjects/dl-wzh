package com.launcherx;

import android.app.*;
import android.appwidget.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.view.*;
import android.view.animation.*;
import android.widget.*;
import java.util.*;

public class MainActivity extends Activity {
    private LinearLayout root, grid, groupStrip;
    private EditText search;
    private final ArrayList<ResolveInfo> apps = new ArrayList<>();
    private final LinkedHashMap<String, ArrayList<String>> groups = new LinkedHashMap<>();
    private boolean drawerVisible = false;
    private AppWidgetHost widgetHost;
    private AppWidgetManager widgetManager;
    private static final int WIDGET_BIND = 901, WIDGET_CONFIG = 902;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(Color.rgb(17,20,35));
        getWindow().setNavigationBarColor(Color.rgb(17,20,35));
        widgetHost = new AppWidgetHost(this, 4421);
        widgetManager = AppWidgetManager.getInstance(this);
        loadApps();
        buildHome();
    }

    @Override protected void onStart() { super.onStart(); widgetHost.startListening(); }
    @Override protected void onStop() { super.onStop(); try { widgetHost.stopListening(); } catch(Exception ignored){} }

    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + .5f); }
    private GradientDrawable shape(int a, int b, int radius, int stroke) {
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{a,b});
        d.setCornerRadius(dp(radius));
        if(stroke != 0) d.setStroke(dp(1), stroke);
        return d;
    }
    private TextView text(String s, int size, int color) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        t.setGravity(Gravity.CENTER); return t;
    }
    private void loadApps() {
        Intent i = new Intent(Intent.ACTION_MAIN, null); i.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = getPackageManager().queryIntentActivities(i, 0);
        Collections.sort(list, (a,b)->String.CASE_INSENSITIVE_ORDER.compare(
            a.loadLabel(getPackageManager()).toString(), b.loadLabel(getPackageManager()).toString()));
        apps.clear(); apps.addAll(list);
    }

    private void buildHome() {
        root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(22), dp(20), dp(14));
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{Color.rgb(19,25,48),Color.rgb(42,48,78),Color.rgb(22,30,52)}));
        setContentView(root);
        TextView brand = text("LauncherX", 27, Color.WHITE); brand.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL);
        brand.setTypeface(null, 1); root.addView(brand, new LinearLayout.LayoutParams(-1, dp(48)));
        TextView sub = text("Tu pantalla, a tu manera", 13, 0xFFBFC9E8);
        sub.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); root.addView(sub, new LinearLayout.LayoutParams(-1, dp(28)));

        LinearLayout actions = new LinearLayout(this); actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(0,dp(12),0,dp(12));
        Button all = button("Aplicaciones"); all.setOnClickListener(v -> showDrawer(""));
        Button add = button("Crear grupo"); add.setOnClickListener(v -> createGroup());
        Button widgets = button("Widgets"); widgets.setOnClickListener(v -> showWidgets());
        actions.addView(all, new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(add, new LinearLayout.LayoutParams(0,dp(48),1));
        actions.addView(widgets, new LinearLayout.LayoutParams(0,dp(48),1));
        root.addView(actions);

        TextView heading = text("Tus grupos", 17, Color.WHITE);
        heading.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); heading.setTypeface(null,1);
        root.addView(heading,new LinearLayout.LayoutParams(-1,dp(42)));
        groupStrip = new LinearLayout(this); groupStrip.setOrientation(LinearLayout.VERTICAL);
        root.addView(groupStrip,new LinearLayout.LayoutParams(-1,0,1));
        renderGroups();

        TextView hint = text("Mantén pulsada una app para añadirla a un grupo", 12, (int)0xFFBFC9E8L);
        root.addView(hint,new LinearLayout.LayoutParams(-1,dp(42)));
        TextView open = text("ABRIR CAJÓN DE APLICACIONES  ↑", 13, Color.WHITE);
        open.setBackground(shape(0x553B82F6,0x554F46E5,24,0x667EA6FF));
        open.setOnClickListener(v->showDrawer(""));
        root.addView(open,new LinearLayout.LayoutParams(-1,dp(54)));
        root.setOnTouchListener((v,e)->{ if(e.getAction()==MotionEvent.ACTION_DOWN) return true; if(e.getAction()==MotionEvent.ACTION_UP){showDrawer("");return true;} return true;});
    }

    private Button button(String label) {
        Button b = new Button(this); b.setText(label); b.setTextSize(11); b.setAllCaps(false);
        b.setTextColor(Color.WHITE); b.setBackground(shape(0x664D75D8,0x664E55A8,18,0x557FA6FF));
        return b;
    }

    private void renderGroups() {
        groupStrip.removeAllViews();
        if(groups.isEmpty()) {
            TextView empty=text("Aún no hay grupos. Pulsa “Crear grupo”.",14,0xFFD5DCF1);
            empty.setBackground(shape((int)0x223FFFFFFL,(int)0x113FFFFFFL,20,(int)0x335FFFFFFL));
            groupStrip.addView(empty,new LinearLayout.LayoutParams(-1,dp(100)));
            return;
        }
        for(String name:groups.keySet()) {
            LinearLayout card=new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14),dp(10),dp(14),dp(10)); card.setBackground(shape(0x334F74B8,0x223A4B82,20,0x447FA6FF));
            TextView title=text(name+"  ·  "+groups.get(name).size()+" apps",16,Color.WHITE);
            title.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); title.setTypeface(null,1);
            card.addView(title,new LinearLayout.LayoutParams(-1,dp(34)));
            LinearLayout row=new LinearLayout(this); row.setOrientation(LinearLayout.HORIZONTAL);
            for(String pkg:groups.get(name)) {
                try {
                    ApplicationInfo ai=getPackageManager().getApplicationInfo(pkg,0);
                    TextView item=text(getPackageManager().getApplicationLabel(ai).toString(),12,Color.WHITE);
                    item.setPadding(dp(8),0,dp(8),0); item.setBackground(shape(0x554F6BA8,0x443D4B79,14,0));
                    item.setOnClickListener(v->launch(pkg));
                    row.addView(item,new LinearLayout.LayoutParams(0,dp(42),1));
                } catch(Exception ignored){}
            }
            card.addView(row);
            card.setOnLongClickListener(v->{new AlertDialog.Builder(this).setTitle(name).setItems(new String[]{"Añadir aplicaciones","Eliminar grupo"},(d,w)->{if(w==0)pickApps(name);else{groups.remove(name);renderGroups();}}).show();return true;});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2); lp.bottomMargin=dp(10); groupStrip.addView(card,lp);
        }
    }

    private void createGroup() {
        EditText input=new EditText(this); input.setSingleLine(true); input.setHint("Nombre del grupo");
        new AlertDialog.Builder(this).setTitle("Nuevo grupo").setView(input)
            .setNegativeButton("Cancelar",null).setPositiveButton("Crear",(d,w)->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()) name="Grupo "+(groups.size()+1);
                if(!groups.containsKey(name)){groups.put(name,new ArrayList<>());renderGroups();pickApps(name);}
            }).show();
    }

    private void pickApps(String group) {
        String[] labels=new String[apps.size()]; boolean[] checked=new boolean[apps.size()];
        for(int n=0;n<apps.size();n++) labels[n]=apps.get(n).loadLabel(getPackageManager()).toString();
        new AlertDialog.Builder(this).setTitle("Añadir a "+group).setMultiChoiceItems(labels,checked,(d,w,c)->checked[w]=c)
            .setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{
                ArrayList<String> target=groups.get(group);
                for(int n=0;n<checked.length;n++) if(checked[n]) {String p=apps.get(n).activityInfo.packageName;if(!target.contains(p))target.add(p);}
                renderGroups();
            }).show();
    }

    private void showDrawer(String query) {
        drawerVisible=true;
        LinearLayout panel=new LinearLayout(this); panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(18),dp(20),dp(18),dp(12));
        panel.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{(int)0xFF192440L,(int)0xFF303B62L}));
        TextView title=text("Aplicaciones",24,Color.WHITE); title.setGravity(Gravity.LEFT|Gravity.CENTER_VERTICAL); title.setTypeface(null,1);
        panel.addView(title,new LinearLayout.LayoutParams(-1,dp(48)));
        EditText filter=new EditText(this); filter.setSingleLine(true); filter.setHint("Buscar aplicaciones"); filter.setTextColor(Color.WHITE); filter.setHintTextColor((int)0xFFBFC9E8L);
        filter.setBackground(shape((int)0x334FFFFFFL,(int)0x224FFFFFFL,18,0x557FA6FF)); filter.setPadding(dp(14),0,dp(14),0);
        panel.addView(filter,new LinearLayout.LayoutParams(-1,dp(48)));
        ScrollView scroll=new ScrollView(this); grid=new LinearLayout(this); grid.setOrientation(LinearLayout.VERTICAL); scroll.addView(grid);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Button back=button("Volver al inicio"); back.setOnClickListener(v->buildHome()); panel.addView(back,new LinearLayout.LayoutParams(-1,dp(48)));
        setContentView(panel); populateDrawer(grid,"");
        filter.addTextChangedListener(new android.text.TextWatcher(){public void beforeTextChanged(CharSequence s,int st,int c,int a){} public void onTextChanged(CharSequence s,int st,int before,int count){populateDrawer(grid,s.toString());} public void afterTextChanged(android.text.Editable e){}});
        panel.setAlpha(0f); panel.animate().alpha(1f).setDuration(220).start();
    }

    private void populateDrawer(LinearLayout target,String q) {
        target.removeAllViews(); LinearLayout row=null; int count=0;
        for(ResolveInfo r:apps) {
            String label=r.loadLabel(getPackageManager()).toString();
            if(!label.toLowerCase().contains(q.toLowerCase())) continue;
            if(count%4==0){row=new LinearLayout(this); target.addView(row,new LinearLayout.LayoutParams(-1,dp(112)));}
            LinearLayout cell=new LinearLayout(this); cell.setGravity(Gravity.CENTER); cell.setOrientation(LinearLayout.VERTICAL);
            ImageView icon=new ImageView(this); try{icon.setImageDrawable(r.loadIcon(getPackageManager()));}catch(Exception ignored){}
            cell.addView(icon,new LinearLayout.LayoutParams(dp(48),dp(48)));
            TextView name=text(label,11,Color.WHITE); name.setMaxLines(2); cell.addView(name,new LinearLayout.LayoutParams(-1,dp(42)));
            final String pkg=r.activityInfo.packageName; cell.setOnClickListener(v->launch(pkg));
            cell.setOnLongClickListener(v->{String[] names=groups.keySet().toArray(new String[0]);if(names.length==0){Toast.makeText(this,"Crea primero un grupo",Toast.LENGTH_SHORT).show();}else new AlertDialog.Builder(this).setTitle("Añadir "+label+" a").setItems(names,(d,w)->{if(!groups.get(names[w]).contains(pkg))groups.get(names[w]).add(pkg);Toast.makeText(this,"Añadida al grupo",Toast.LENGTH_SHORT).show();}).show();return true;});
            row.addView(cell,new LinearLayout.LayoutParams(0,-1,1)); count++;
        }
        if(count==0) target.addView(text("No se encontraron aplicaciones",14,Color.WHITE));
    }

    private void launch(String pkg) {
        Intent i=getPackageManager().getLaunchIntentForPackage(pkg);
        if(i!=null){i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);try{startActivity(i);}catch(Exception e){Toast.makeText(this,"No se pudo abrir la aplicación",Toast.LENGTH_SHORT).show();}}
    }

    private void showWidgets() {
        List<AppWidgetProviderInfo> providers=widgetManager.getInstalledProviders();
        if(providers.isEmpty()){new AlertDialog.Builder(this).setMessage("No hay proveedores de widgets disponibles en el dispositivo.").setPositiveButton("Aceptar",null).show();return;}
        String[] names=new String[providers.size()];
        for(int i=0;i<providers.size();i++) names[i]=providers.get(i).loadLabel(getPackageManager())+" — "+providers.get(i).provider.getPackageName();
        new AlertDialog.Builder(this).setTitle("Widgets disponibles").setItems(names,(d,w)->addWidget(providers.get(w))).setNegativeButton("Cerrar",null).show();
    }

    private void addWidget(AppWidgetProviderInfo info) {
        int id=widgetHost.allocateAppWidgetId();
        boolean bound=widgetManager.bindAppWidgetIdIfAllowed(id,info.provider);
        if(!bound) {
            Intent bind=new Intent(AppWidgetManager.ACTION_APPWIDGET_BIND);
            bind.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,id);
            bind.putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER,info.provider);
            startActivityForResult(bind,WIDGET_BIND);
            Toast.makeText(this,"Confirma el permiso del widget en la siguiente pantalla",Toast.LENGTH_LONG).show();
        } else showWidgetView(id,info);
    }

    private void showWidgetView(int id,AppWidgetProviderInfo info) {
        try {
            AppWidgetHostView view=widgetHost.createView(this,id,info); view.setAppWidget(id,info);
            new AlertDialog.Builder(this).setTitle("Vista previa del widget").setView(view)
                .setPositiveButton("Listo",(d,w)->Toast.makeText(this,"Widget autorizado. Para colocarlo, usa el panel de widgets del sistema.",Toast.LENGTH_LONG).show())
                .setNegativeButton("Cerrar",(d,w)->widgetHost.deleteAppWidgetId(id)).show();
        } catch(Exception e){Toast.makeText(this,"No se pudo cargar el widget",Toast.LENGTH_SHORT).show();}
    }

    @Override protected void onActivityResult(int request,int result,Intent data) {
        super.onActivityResult(request,result,data);
        if(request==WIDGET_BIND && result==RESULT_OK && data!=null) {
            int id=data.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
            AppWidgetProviderInfo info=widgetManager.getAppWidgetInfo(id);
            if(info!=null) showWidgetView(id,info);
        }
    }

    @Override public void onBackPressed() { if(!drawerVisible){super.onBackPressed();} else {drawerVisible=false;buildHome();} }
}
