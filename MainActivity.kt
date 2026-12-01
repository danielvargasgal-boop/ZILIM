package br.com.agroestoque

import android.app.Activity
import android.os.Bundle
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Product(val id: Long, val name: String, val bula: String, val qty: Double, val unit: String)
data class Pending(val productId: Long, val name: String, val qty: Double, val unit: String)

class StockDb(ctx: android.content.Context) : SQLiteOpenHelper(ctx, "agroestoque.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE products(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT UNIQUE NOT NULL, bula TEXT NOT NULL, qty REAL NOT NULL, unit TEXT NOT NULL)")
        db.execSQL("CREATE TABLE movements(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, type TEXT NOT NULL, product TEXT NOT NULL, qty REAL NOT NULL, unit TEXT NOT NULL, batch_id TEXT NOT NULL)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun products(): List<Product> {
        val out = mutableListOf<Product>()
        readableDatabase.rawQuery("SELECT id,name,bula,qty,unit FROM products ORDER BY name", null).use { c ->
            while (c.moveToNext()) out.add(Product(c.getLong(0), c.getString(1), c.getString(2), c.getDouble(3), c.getString(4)))
        }
        return out
    }
    fun add(name: String, bula: String, qty: Double, unit: String): Boolean {
        val v = ContentValues().apply { put("name", name); put("bula", bula); put("qty", qty); put("unit", unit) }
        return writableDatabase.insert("products", null, v) != -1L
    }
    fun registerBatch(lines: List<Pending>): String? {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (line in lines) {
                val c = db.rawQuery("SELECT qty FROM products WHERE id=?", arrayOf(line.productId.toString()))
                val current = if (c.moveToFirst()) c.getDouble(0) else { c.close(); throw Exception("Produto não encontrado.") }
                c.close()
                if (line.qty <= 0 || line.qty > current) throw Exception("Estoque insuficiente para ${line.name}.")
            }
            val stamp = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale("pt", "BR")).format(Date())
            val batch = System.currentTimeMillis().toString()
            for (line in lines) {
                db.execSQL("UPDATE products SET qty=qty-? WHERE id=?", arrayOf(line.qty, line.productId))
                val v = ContentValues().apply {
                    put("date", stamp); put("type", "SAÍDA"); put("product", line.name)
                    put("qty", line.qty); put("unit", line.unit); put("batch_id", batch)
                }
                db.insert("movements", null, v)
            }
            db.setTransactionSuccessful()
            return null
        } catch (e: Exception) {
            return e.message ?: "Não foi possível registrar."
        } finally { db.endTransaction() }
    }
    fun history(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.rawQuery("SELECT date,product,qty,unit,batch_id FROM movements ORDER BY id DESC LIMIT 150", null).use { c ->
            while (c.moveToNext()) out.add("${c.getString(0)}\n${c.getString(1)}  •  -${fmt(c.getDouble(2))} ${c.getString(3)}")
        }
        return out
    }
}

class MainActivity : Activity() {
    private lateinit var db: StockDb
    private lateinit var root: LinearLayout
    private val pending = mutableListOf<Pending>()
    private var page = "saida"
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = StockDb(this)
        showPage()
    }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun text(s: String, size: Float = 16f, bold: Boolean = false): TextView =
        TextView(this).apply { text=s; textSize=size; setTextColor(0xFF202820.toInt()); if(bold) setTypeface(null, Typeface.BOLD); setPadding(0,dp(6),0,dp(6)) }
    private fun button(s: String, action: () -> Unit): Button =
        Button(this).apply { text=s; isAllCaps=false; setOnClickListener { action() } }
    private fun field(hint: String, multi: Boolean = false): EditText =
        EditText(this).apply { this.hint=hint; textSize=16f; if(multi){ minLines=3; gravity=Gravity.TOP } }
    private fun showPage() {
        root = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(16),dp(12),dp(16),dp(20)); setBackgroundColor(0xFFF6F8F5.toInt()) }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        setContentView(root)
        content.addView(text("🌱 AgroEstoque", 26f, true))
        content.addView(text("Controle de estoque • funciona offline", 13f))
        val nav = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        listOf("Saída em lote" to "saida", "Cadastrar" to "cadastro", "Estoque" to "estoque", "Histórico" to "historico").forEach { (label,key) ->
            nav.addView(Button(this).apply { text=label; textSize=11f; isAllCaps=false; setOnClickListener { page=key; pending.clear(); showPage() } },
                LinearLayout.LayoutParams(0,dp(48),1f))
        }
        content.addView(nav)
        content.addView(text("────────────────────────────────", 12f))
        when(page) {
            "cadastro" -> cadastro(content)
            "estoque" -> estoque(content)
            "historico" -> historico(content)
            else -> saida(content)
        }
    }
    private fun cadastro(c: LinearLayout) {
        c.addView(text("Cadastrar defensivo",20f,true))
        val n=field("Nome do produto"); c.addView(n)
        val b=field("Bula: cole o link ou anote a referência",true); c.addView(b)
        val q=field("Quantidade inicial (ex.: 20)"); q.inputType= android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; c.addView(q)
        val u=Spinner(this); val units=listOf("L","mL","kg","g","un"); u.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,units); c.addView(u)
        c.addView(button("Salvar produto") {
            val amount=q.text.toString().replace(",",".").toDoubleOrNull()
            if(n.text.isBlank() || b.text.isBlank() || amount==null || amount<0) { msg("Preencha nome, bula e quantidade válida."); return@button }
            if(db.add(n.text.toString().trim(),b.text.toString().trim(),amount,u.selectedItem.toString())) {
                msg("Produto cadastrado."); page="estoque"; showPage()
            } else msg("Não foi possível cadastrar. Verifique se o nome já existe.")
        })
    }
    private fun saida(c: LinearLayout) {
        c.addView(text("Saída de vários produtos",20f,true))
        c.addView(text("Adicione os itens e confirme tudo de uma vez. O estoque só baixa após a confirmação."))
        val products=db.products()
        if(products.isEmpty()) { c.addView(text("Cadastre os produtos primeiro.")); return }
        val sp=Spinner(this)
        sp.adapter=ArrayAdapter(this,android.R.layout.simple_spinner_dropdown_item,products.map { "${it.name} • saldo ${fmt(it.qty)} ${it.unit}" })
        c.addView(sp)
        val amount=field("Quantidade a retirar"); amount.inputType=android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; c.addView(amount)
        c.addView(button("Adicionar à lista") {
            val p=products[sp.selectedItemPosition]
            val q=amount.text.toString().replace(",",".").toDoubleOrNull()
            if(q==null || q<=0) { msg("Informe uma quantidade válida."); return@button }
            if(pending.any { it.productId==p.id }) { msg("Esse produto já está na lista."); return@button }
            if(q>p.qty) { msg("Quantidade maior que o saldo disponível."); return@button }
            pending.add(Pending(p.id,p.name,q,p.unit)); showPage()
        })
        c.addView(text("Lista de retirada",18f,true))
        if(pending.isEmpty()) c.addView(text("Nenhum produto adicionado."))
        pending.forEachIndexed { index, item ->
            c.addView(text("${item.name}  •  ${fmt(item.qty)} ${item.unit}"))
            c.addView(button("Remover ${item.name}") { pending.removeAt(index); showPage() })
        }
        if(pending.isNotEmpty()) {
            c.addView(button("CONFIRMAR TODAS AS SAÍDAS") {
                val error=db.registerBatch(pending.toList())
                if(error==null) { pending.clear(); msg("Saída em lote registrada e estoque atualizado."); showPage() }
                else msg(error)
            })
        }
    }
    private fun estoque(c: LinearLayout) {
        c.addView(text("Estoque atual",20f,true))
        val ps=db.products()
        if(ps.isEmpty()) c.addView(text("Nenhum produto cadastrado."))
        ps.forEach { p ->
            c.addView(text("${p.name}  •  ${fmt(p.qty)} ${p.unit}",18f,true))
            c.addView(text("Bula: ${p.bula}",13f))
            c.addView(text("────────────────────────────────",12f))
        }
    }
    private fun historico(c: LinearLayout) {
        c.addView(text("Histórico de movimentações",20f,true))
        val rows=db.history()
        if(rows.isEmpty()) c.addView(text("Nenhuma saída registrada."))
        rows.forEach { c.addView(text(it,15f)); c.addView(text("────────────────────────────────",12f)) }
    }
    private fun msg(s:String) = Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun fmt(v:Double)= if(v%1.0==0.0) v.toLong().toString() else String.format(Locale("pt","BR"),"%.3f",v)
}
