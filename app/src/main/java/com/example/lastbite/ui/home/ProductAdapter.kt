
package com.example.lastbite.ui.home

import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.lastbite.R
import com.example.lastbite.data.model.Product
import java.text.NumberFormat
import java.util.Locale
import java.text.SimpleDateFormat
import java.util.TimeZone

class ProductAdapter(
    private var products: List<Product>,
    private val onItemClick: (Product) -> Unit
) : RecyclerView.Adapter<ProductAdapter.ProductViewHolder>() {

    class ProductViewHolder(itemView: View) :
        RecyclerView.ViewHolder(itemView) {

        val ivProductImage: ImageView =
            itemView.findViewById(R.id.ivProductImage)

        val tvStoreName: TextView =
            itemView.findViewById(R.id.tvStoreName)

        val tvProductName: TextView =
            itemView.findViewById(R.id.tvProductName)

        val tvDiscountRate: TextView =
            itemView.findViewById(R.id.tvDiscountRate)

        val tvDiscountPrice: TextView =
            itemView.findViewById(R.id.tvDiscountPrice)

        val tvOriginalPrice: TextView =
            itemView.findViewById(R.id.tvOriginalPrice)

        val tvDeadline: TextView =
            itemView.findViewById(R.id.tvDeadline)

        val tvStock: TextView =
            itemView.findViewById(R.id.tvStock)
    }

    override fun onCreateViewHolder(
        parent: ViewGroup,
        viewType: Int
    ): ProductViewHolder {

        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_product, parent, false)

        return ProductViewHolder(view)
    }

    override fun onBindViewHolder(
        holder: ProductViewHolder,
        position: Int
    ) {

        val product = products[position]

        val numberFormat =
            NumberFormat.getNumberInstance(Locale.KOREA)

        // 상품 이미지
        Glide.with(holder.itemView)
            .load(product.imageUrl)
            .placeholder(R.drawable.ic_product_placeholder)
            .error(R.drawable.ic_product_placeholder)
            .centerCrop()
            .into(holder.ivProductImage)

        // 매장명 및 상품명
        holder.tvStoreName.text = product.storeName
        holder.tvProductName.text = product.name

        holder.tvDiscountRate.text = "${product.discountRate}%"

        // 할인 가격
        holder.tvDiscountPrice.text =
            "${numberFormat.format(product.discountPrice)}원"

        // 기존 가격
        holder.tvOriginalPrice.text =
            "${numberFormat.format(product.originalPrice)}원"

        // 기존 가격 취소선
        holder.tvOriginalPrice.paintFlags =
            holder.tvOriginalPrice.paintFlags or
                    Paint.STRIKE_THRU_TEXT_FLAG

        // 판매 마감 시간
        holder.tvDeadline.text =
            formatDeadline(product.deadline)

        // 남은 재고
        holder.tvStock.text =
            "${numberFormat.format(product.stock)}개 남았어요"

        // 상품 클릭
        holder.itemView.setOnClickListener {
            onItemClick(product)
        }
    }

    private fun formatDeadline(value: String): String {
        // 서버의 ISO-8601 시간(UTC 또는 offset)을 한국 시간으로 변환.
        // 초 미만은 표시하지 않으며 API 24에서도 동작한다.
        val match = Regex("""^(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(?:\.\d{1,9})?(Z|[+-]\d{2}:\d{2})$""")
            .matchEntire(value) ?: return "마감 시간 확인 필요"
        return try {
            val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US)
            parser.isLenient = false
            val date = parser.parse(match.groupValues[1] + match.groupValues[2])
                ?: return "마감 시간 확인 필요"
            val formatter = SimpleDateFormat("M/d HH:mm", Locale.KOREA)
            formatter.timeZone = TimeZone.getTimeZone("Asia/Seoul")
            val dayFormatter = SimpleDateFormat("yyyy-MM-dd", Locale.KOREA)
            dayFormatter.timeZone = formatter.timeZone
            val formatted = formatter.format(date)
            if (dayFormatter.format(date) == dayFormatter.format(java.util.Date())) {
                "오늘 ${formatted.substringAfter(' ')} 마감"
            } else {
                "$formatted 마감"
            }
        } catch (e: java.text.ParseException) {
            "마감 시간 확인 필요"
        }
    }

    override fun getItemCount(): Int {
        return products.size
    }

    // 검색 및 카테고리 필터링
    fun updateProducts(newProducts: List<Product>) {

        products = newProducts

        notifyDataSetChanged()
    }
}
