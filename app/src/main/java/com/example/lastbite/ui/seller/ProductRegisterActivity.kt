package com.example.lastbite.ui.seller

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.lastbite.R
import com.example.lastbite.data.model.Store
import com.example.lastbite.data.repository.StoreRepository
import com.example.lastbite.data.repository.ProductRepository
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.roundToInt
import com.example.lastbite.data.model.ProductCreateRequest
import okhttp3.MultipartBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.text.SimpleDateFormat
import java.util.Locale

class ProductRegisterActivity : AppCompatActivity() {
    private var productId: Long? = null
    private val editId by lazy { intent.getLongExtra("editProductId", -1L).takeIf { it > 0 } }
    private var existingPhotos = emptyList<com.example.lastbite.data.model.ProductImage>()
    private val removedImages = mutableSetOf<Long>()
    private var editWriteStarted = false
    private fun photoCount() = existingPhotos.count { it.imageId !in removedImages } + photos.size
    private var ready = false
    private var uploaded = 0
    private var busy = false
    private var uncertain = false
    private val repository = ProductRepository()
    private val photos = mutableListOf<Uri>()
    private val stores = mutableListOf<Store>()
    private val categories = mutableListOf<Long>()
    private val deadline = Calendar.getInstance(TimeZone.getTimeZone("Asia/Seoul"))
    private var timeSelected = false
    private val picker = registerForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (!busy && !uncertain && ready) photos.addAll(uris.distinct().filterNot { it in photos }.take((5 - photoCount()).coerceAtLeast(0)))
        renderPhotos()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_register)
        if (editId != null) {
            findViewById<TextView>(R.id.tvRegisterTitle).text = "상품 수정"
            findViewById<Button>(R.id.btnRegister).text = "수정 완료"
        }
        lockForm(true)
        findViewById<Button>(R.id.btnBack).setOnClickListener { if (!busy) finish() }
        findViewById<Button>(R.id.btnPhotos).setOnClickListener {
            if (photoCount() < 5) picker.launch("image/*")
            else Toast.makeText(this, "최대 5장까지 선택할 수 있습니다.", Toast.LENGTH_SHORT).show()
        }
        val description = findViewById<EditText>(R.id.etDescription)
        description.doAfterTextChanged { findViewById<TextView>(R.id.tvCount).text = "${it?.length ?: 0} / 2000" }
        val original = findViewById<EditText>(R.id.etOriginal)
        val discount = findViewById<EditText>(R.id.etDiscount)
        fun updateRate() {
            val a = original.text.toString().toIntOrNull() ?: 0
            val b = discount.text.toString().toIntOrNull() ?: 0
            val rate = if (a > b && b > 0) ((a-b).toDouble()/a*100).roundToInt() else 0
            findViewById<TextView>(R.id.tvRate).text = "할인율 $rate%"
        }
        original.doAfterTextChanged { updateRate() }
        discount.doAfterTextChanged { updateRate() }
        val stock = findViewById<EditText>(R.id.etStock)
        findViewById<Button>(R.id.btnMinus).setOnClickListener { stock.setText(((stock.text.toString().toIntOrNull() ?: 1).coerceAtLeast(if (editId == null) 2 else 1)-1).toString()) }
        findViewById<Button>(R.id.btnPlus).setOnClickListener { stock.setText(((stock.text.toString().toIntOrNull() ?: 0).coerceIn(0, Int.MAX_VALUE-1)+1).toString()) }
        fun showDate() { findViewById<Button>(R.id.btnDate).text = "${deadline.get(Calendar.YEAR)}년 ${deadline.get(Calendar.MONTH)+1}월 ${deadline.get(Calendar.DAY_OF_MONTH)}일" }
        showDate()
        findViewById<Button>(R.id.btnDate).setOnClickListener {
            DatePickerDialog(this, { _, y, m, d -> deadline.set(y,m,d); showDate() }, deadline.get(Calendar.YEAR),deadline.get(Calendar.MONTH),deadline.get(Calendar.DAY_OF_MONTH)).apply { datePicker.minDate = System.currentTimeMillis(); show() }
        }
        findViewById<Button>(R.id.btnTime).setOnClickListener {
            TimePickerDialog(this, { _, h, m ->
                deadline.set(Calendar.HOUR_OF_DAY,h); deadline.set(Calendar.MINUTE,m); deadline.set(Calendar.SECOND,0); deadline.set(Calendar.MILLISECOND,0)
                timeSelected = true
                findViewById<Button>(R.id.btnTime).text = String.format(java.util.Locale.KOREA,"%02d:%02d",h,m)
            },deadline.get(Calendar.HOUR_OF_DAY),deadline.get(Calendar.MINUTE),true).show()
        }
        findViewById<Button>(R.id.btnRegister).setOnClickListener { submit() }
        styleForm(window.decorView)
        loadOptions()
    }
    private fun styleForm(view: View) {
        val color = when (view.tag) {
            "registerCard" -> "#FFFFFF"
            "registerField" -> "#F4F5F6"
            "registerRate" -> "#E4EFE5"
            else -> null
        }
        if (color != null) {
            view.background = android.graphics.drawable.GradientDrawable().apply {
                setColor(android.graphics.Color.parseColor(color))
                cornerRadius = 12 * resources.displayMetrics.density
                if (view.tag == "registerField") setStroke(resources.displayMetrics.density.toInt().coerceAtLeast(1), android.graphics.Color.parseColor("#E8E8E8"))
            }
        }
        if (view is android.view.ViewGroup) {
            for (i in 0 until view.childCount) styleForm(view.getChildAt(i))
        }
    }
    private fun loadOptions() {
        val message = findViewById<TextView>(R.id.tvMessage)
        message.text = "매장 및 카테고리 불러오는 중…"
        lifecycleScope.launch {
            val storeResult = StoreRepository(this@ProductRegisterActivity).getMyStores()
            val categoryResult = ProductRepository().getCategories()
            stores.clear(); stores.addAll(storeResult.getOrNull().orEmpty().filter { it.status == "ACTIVE" })
            findViewById<Spinner>(R.id.spStore).adapter = ArrayAdapter(this@ProductRegisterActivity, android.R.layout.simple_spinner_dropdown_item, stores.map { it.name })
            val spinner = findViewById<Spinner>(R.id.spCategory)
            categories.clear()
            val names = mutableListOf("카테고리를 선택하세요")
            categoryResult.getOrNull()?.forEach { item ->
                val obj = item.asJsonObject
                names.add(obj.get("name").asString)
                categories.add(obj.get("categoryId").asLong)
            }
            spinner.adapter = ArrayAdapter(this@ProductRegisterActivity, android.R.layout.simple_spinner_item, names).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            spinner.isEnabled = categories.isNotEmpty()
            message.text = when {
                storeResult.isFailure -> storeResult.exceptionOrNull()?.message ?: "매장 조회 실패"
                categoryResult.isFailure -> categoryResult.exceptionOrNull()?.message ?: "카테고리 조회 실패"
                stores.isEmpty() -> "활성 매장을 먼저 등록해 주세요."
                categories.isEmpty() -> "등록 가능한 카테고리가 없습니다."
                else -> ""
            }
            ready = stores.isNotEmpty() && categories.isNotEmpty() && storeResult.isSuccess && categoryResult.isSuccess
            if (ready && editId != null) {
                val result = repository.getMyProduct(requireNotNull(editId))
                val p = result.getOrNull()
                if (p == null) { message.text = result.exceptionOrNull()?.message ?: "상품 조회 실패"; ready = false }
                else {
                    val si = stores.indexOfFirst { it.storeId == p.storeId }
                    val ci = categories.indexOf(p.categoryId)
                    val date = try {
                        val normalized = p.deadline.replace(Regex("\\.\\d+(?=Z$|[+-]\\d{2}:\\d{2}$)"), "")
                        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { isLenient = false }.parse(normalized)
                    } catch (e: Exception) { null }
                    if (si < 0 || ci < 0 || date == null || p.status !in listOf("ON_SALE", "SOLD_OUT") || date.time <= System.currentTimeMillis()) {
                        ready = false; message.text = "수정 가능한 상품 정보가 아닙니다. 목록을 새로고침해 주세요."
                    } else {
                        findViewById<Spinner>(R.id.spStore).setSelection(si)
                        spinner.setSelection(ci + 1)
                        findViewById<EditText>(R.id.etName).setText(p.name)
                        findViewById<EditText>(R.id.etDescription).setText(p.description.orEmpty())
                        findViewById<EditText>(R.id.etOriginal).setText(p.originalPrice.toString())
                        findViewById<EditText>(R.id.etDiscount).setText(p.discountPrice.toString())
                        findViewById<EditText>(R.id.etStock).setText(p.stock.toString())
                        deadline.time = date; timeSelected = true
                        findViewById<Button>(R.id.btnDate).text = "${deadline.get(Calendar.YEAR)}년 ${deadline.get(Calendar.MONTH)+1}월 ${deadline.get(Calendar.DAY_OF_MONTH)}일"
                        findViewById<Button>(R.id.btnTime).text = String.format(Locale.KOREA,"%02d:%02d",deadline.get(Calendar.HOUR_OF_DAY),deadline.get(Calendar.MINUTE))
                        val images = repository.getImages(requireNotNull(editId))
                        if (images.isFailure) {
                            ready = false
                            message.text = images.exceptionOrNull()?.message ?: "사진 조회 실패"
                        } else {
                            existingPhotos = images.getOrThrow().sortedBy { it.sortOrder }
                        }
                        renderPhotos()
                    }
                }
            }
            lockForm(!ready)
            findViewById<Button>(R.id.btnRegister).isEnabled = ready
        }
    }
    private fun renderPhotos() {
        val row = findViewById<LinearLayout>(R.id.photoRow)
        row.removeAllViews()
        val size = (88 * resources.displayMetrics.density).toInt()
        existingPhotos.filter { it.imageId !in removedImages }.forEach { photo ->
            val image = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(size,size).apply { marginEnd = (8*resources.displayMetrics.density).toInt() }; scaleType = ImageView.ScaleType.CENTER_CROP; contentDescription = "기존 상품 사진" }
            Glide.with(this).load(photo.imageUrl).into(image)
            image.setOnClickListener {
                if (busy || uncertain || !ready) return@setOnClickListener
                androidx.appcompat.app.AlertDialog.Builder(this)
                    .setMessage("이 사진을 삭제할까요? 수정 완료 시 반영됩니다.")
                    .setPositiveButton("삭제") { _, _ -> removedImages.add(photo.imageId); renderPhotos() }
                    .setNegativeButton("취소", null).show()
            }
            row.addView(image)
        }
        photos.forEach { uri ->
            val image = ImageView(this).apply { layoutParams = LinearLayout.LayoutParams(size,size).apply { marginEnd = (8*resources.displayMetrics.density).toInt() }; scaleType = ImageView.ScaleType.CENTER_CROP; contentDescription = "선택 사진 삭제" }
            Glide.with(this).load(uri).into(image)
            image.setOnClickListener { if (busy || productId != null || uncertain) return@setOnClickListener; androidx.appcompat.app.AlertDialog.Builder(this).setMessage("이 사진을 삭제할까요?").setPositiveButton("삭제") { _, _ -> photos.remove(uri); renderPhotos() }.setNegativeButton("취소",null).show() }
            row.addView(image)
        }
        findViewById<Button>(R.id.btnPhotos).text = "사진 추가 (${photoCount()}/5)"
    }

    private fun lockForm(locked: Boolean) {
        listOf(R.id.spStore,R.id.spCategory,R.id.etName,R.id.etDescription,R.id.etOriginal,R.id.etDiscount,R.id.etStock,R.id.btnMinus,R.id.btnPlus,R.id.btnDate,R.id.btnTime,R.id.btnPhotos).forEach { findViewById<View>(it).isEnabled = !locked && !(editId != null && it == R.id.spStore) }
    }

    private fun submit() {
        if (busy || uncertain || !ready) return
        val button = findViewById<Button>(R.id.btnRegister)
        val message = findViewById<TextView>(R.id.tvMessage)
        fun value(id: Int) = findViewById<EditText>(id).text.toString().trim()
        fun fail(text: String) { message.text = text; Toast.makeText(this,text,Toast.LENGTH_LONG).show() }
        val data = if (productId == null) {
            val store = stores.getOrNull(findViewById<Spinner>(R.id.spStore).selectedItemPosition) ?: return fail("매장을 선택해 주세요.")
            val category = categories.getOrNull(findViewById<Spinner>(R.id.spCategory).selectedItemPosition-1) ?: return fail("카테고리를 선택해 주세요.")
            val name = value(R.id.etName)
            val original = value(R.id.etOriginal).toIntOrNull() ?: 0
            val discount = value(R.id.etDiscount).toIntOrNull() ?: 0
            val stock = value(R.id.etStock).toIntOrNull() ?: 0
            if (name.isBlank() || name.length > 100) return fail("상품명을 확인해 주세요.")
            if (original <= 0 || discount <= 0 || discount >= original) return fail("할인 가격은 정상 가격보다 낮아야 합니다.")
            if (stock < (if (editId == null) 1 else 0) || value(R.id.etStock).toIntOrNull() == null) return fail("판매 수량을 확인해 주세요.")
            if (value(R.id.etDescription).length > 2000) return fail("설명은 2000자 이하로 입력해 주세요.")
            if (!timeSelected || deadline.timeInMillis <= System.currentTimeMillis()) return fail("현재보다 이후의 마감 시간을 선택해 주세요.")
            val format = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).apply { timeZone = deadline.timeZone }
            ProductCreateRequest(store.storeId,category,name,value(R.id.etDescription).ifBlank { null },original,discount,stock,format.format(deadline.time))
        } else null
        busy = true; requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LOCKED; lockForm(true); button.isEnabled = false
        lifecycleScope.launch {
            try {
                // Validate all remaining photos before creating the product.
                for (i in uploaded until photos.size) { preparePhoto(photos[i]) }
                if (data != null) {
                    message.text = "상품 저장 중…"
                    if (editId != null) {
                        editWriteStarted = true
                        repository.updateProduct(requireNotNull(editId), com.example.lastbite.data.model.ProductUpdateRequest(data.categoryId,data.name,data.description,data.originalPrice,data.discountPrice,data.stock,data.deadline)).getOrThrow()
                        val id = requireNotNull(editId)
                        // Free image slots before adding replacements.
                        for (imageId in removedImages) {
                            message.text = "기존 사진 삭제 중…"
                            repository.deleteImage(id, imageId).getOrThrow()
                        }
                        for ((index, uri) in photos.withIndex()) {
                            message.text = "사진 업로드 중 (${index+1}/${photos.size})"
                            repository.uploadImage(id, preparePhoto(uri)).getOrThrow()
                        }
                        Toast.makeText(this@ProductRegisterActivity,"상품 수정이 완료되었습니다.",Toast.LENGTH_LONG).show()
                        finish()
                        return@launch
                    }
                    val result = repository.createProduct(data)
                    if (result.isFailure) {
                        // A lost response may mean the server already saved the product.
                        uncertain = true
                        throw IllegalStateException("상품 저장 결과를 확인할 수 없습니다. 내 상품 목록을 확인한 후 다시 등록해 주세요. " + result.exceptionOrNull()?.message.orEmpty())
                    }
                    productId = result.getOrThrow().id
                }
                while (uploaded < photos.size) {
                    message.text = "사진 업로드 중 (${uploaded+1}/${photos.size})"
                    val part = preparePhoto(photos[uploaded])
                    repository.uploadImage(requireNotNull(productId),part).getOrThrow()
                    uploaded++
                }
                Toast.makeText(this@ProductRegisterActivity,"상품 등록이 완료되었습니다.",Toast.LENGTH_LONG).show()
                finish()
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                if (editWriteStarted) {
                    uncertain = true
                    fail("일부 변경이 저장되었을 수 있습니다. 상품 목록으로 돌아가 실제 사진을 확인한 후 다시 수정해 주세요. ${e.message.orEmpty()}")
                } else fail(if (productId != null) "상품은 저장되었습니다. 사진 ${uploaded}/${photos.size}장 완료. ${e.message}" else e.message ?: "등록 실패")
            } finally {
                busy = false
                if (!isFinishing) {
                    if (productId == null && !uncertain) requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    lockForm(productId != null || uncertain)
                    button.isEnabled = !uncertain
                    button.text = if (productId != null) "남은 사진 다시 업로드" else if (editId != null) "수정 완료" else "상품 등록"
                }
            }
        }
    }

    private suspend fun preparePhoto(uri: Uri): MultipartBody.Part = withContext(Dispatchers.IO) {
        val limit = 10 * 1024 * 1024
        val bytes = contentResolver.openInputStream(uri)?.use { input ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val n = input.read(buffer)
                if (n < 0) break
                require(output.size() + n <= limit) { "사진은 10MB 이하만 등록할 수 있습니다." }
                output.write(buffer,0,n)
            }
            output.toByteArray()
        } ?: error("사진을 읽을 수 없습니다.")
        val mime = when {
            bytes.size >= 3 && bytes[0] == 0xff.toByte() && bytes[1] == 0xd8.toByte() && bytes[2] == 0xff.toByte() -> "image/jpeg"
            bytes.size >= 8 && bytes.copyOfRange(0,8).contentEquals(byteArrayOf(0x89.toByte(),80,78,71,13,10,26,10)) -> "image/png"
            bytes.size >= 12 && String(bytes,0,4,Charsets.US_ASCII)=="RIFF" && String(bytes,8,4,Charsets.US_ASCII)=="WEBP" -> "image/webp"
            else -> error("JPEG, PNG, WEBP 사진만 등록할 수 있습니다.")
        }
        MultipartBody.Part.createFormData("file", "photo." + mime.substringAfter('/'), bytes.toRequestBody(mime.toMediaType()))
    }

    @Deprecated("Deprecated in Android")
    override fun onBackPressed() { if (!busy) super.onBackPressed() }
}
