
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
            .load(ProductImages.source(product.id, product.imageUrl))
            .placeholder(R.drawable.ic_product_placeholder)
            .error(R.drawable.ic_product_placeholder)
            .centerCrop()
            .into(holder.ivProductImage)

        // 매장명 및 상품명
        holder.tvStoreName.text = product.storeName
        holder.tvProductName.text = product.name

        // 할인율 계산
        val discountRate = if (product.originalPrice > 0) {
            ((product.originalPrice - product.discountPrice)
                .toDouble() / product.originalPrice * 100).toInt()
        } else {
            0
        }

        holder.tvDiscountRate.text = "${discountRate}%"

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
            "마감 ${product.deadline}"

        // 남은 재고
        holder.tvStock.text =
            when {
                com.example.lastbite.ui.reservation.DemoReservationStore.closed(product.deadline) -> "판매 마감"
                product.stock <= 0 -> "품절"
                else -> "남은 수량 ${product.stock}개"
            }

        // 상품 클릭
        holder.itemView.setOnClickListener {
            onItemClick(product)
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
