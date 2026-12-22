package com.example.comnhalacanh.data.local

import com.example.comnhalacanh.domain.model.IngredientCatalogItem

/**
 * Minimal bootstrap catalog metadata for canonical backend ingredient IDs so pantry items
 * display readable Vietnamese names and valid units before the first network fetch completes.
 * Never used to fabricate recipes, recommendations, or AI replies.
 */
object SeedFallbackCatalog {
    val items: List<IngredientCatalogItem> = listOf(
        IngredientCatalogItem("thit-ba-chi", "Thịt ba chỉ", "raw", "Tươi sống", "meat", "g", listOf("g", "kg")),
        IngredientCatalogItem("trung-ga", "Trứng gà", "raw", "Tươi sống", "egg", "qua", listOf("qua", "g")),
        IngredientCatalogItem("nuoc-dua", "Nước dừa", "fresh", "Tươi", "liquid", "ml", listOf("ml", "l", "g")),
        IngredientCatalogItem("hanh-tim", "Hành tím", "raw", "Tươi", "aromatic", "cu", listOf("cu", "g")),
        IngredientCatalogItem("nuoc-mam", "Nước mắm", "prepared", "Đóng chai", "seasoning", "thia-canh", listOf("thia-canh", "thia-ca-phe", "ml", "g")),
        IngredientCatalogItem("duong", "Đường", "prepared", "Khô", "seasoning", "thia-canh", listOf("thia-canh", "thia-ca-phe", "g")),
        IngredientCatalogItem("tieu", "Tiêu", "ground", "Xay", "seasoning", "g", listOf("g", "thia-ca-phe")),
        IngredientCatalogItem("rau-ngot", "Rau ngót", "raw", "Tươi", "vegetable", "g", listOf("g", "kg")),
        IngredientCatalogItem("tom-tuoi", "Tôm tươi", "raw", "Tươi sống", "seafood", "g", listOf("g", "kg"), listOf("shrimp")),
        IngredientCatalogItem("nuoc", "Nước", "plain", "Nước lọc", "liquid", "ml", listOf("ml", "l")),
        IngredientCatalogItem("dau-an", "Dầu ăn", "prepared", "Đóng chai", "oil", "thia-canh", listOf("thia-canh", "thia-ca-phe", "ml", "g")),
        IngredientCatalogItem("muoi", "Muối", "prepared", "Khô", "seasoning", "thia-ca-phe", listOf("thia-ca-phe", "g")),
        IngredientCatalogItem("rau-muong", "Rau muống", "raw", "Tươi", "vegetable", "g", listOf("g", "kg")),
        IngredientCatalogItem("toi", "Tỏi", "raw", "Tươi", "aromatic", "tep", listOf("tep", "cu", "g")),
        IngredientCatalogItem("nuoc-tuong", "Nước tương", "prepared", "Đóng chai", "seasoning", "thia-canh", listOf("thia-canh", "thia-ca-phe", "ml", "g")),
        IngredientCatalogItem("dau-hu-chien", "Đậu hũ chiên", "fried", "Đã chiên", "protein", "mieng", listOf("mieng", "g")),
        IngredientCatalogItem("dau-hu-trang", "Đậu hũ trắng", "raw", "Chưa chiên", "protein", "bia", listOf("bia", "mieng", "g")),
        IngredientCatalogItem("ca-chua", "Cà chua", "raw", "Tươi", "vegetable", "qua", listOf("qua", "g")),
        IngredientCatalogItem("hanh-la", "Hành lá", "raw", "Tươi", "aromatic", "nhanh", listOf("nhanh", "g")),
        IngredientCatalogItem("nam-huong", "Nấm hương", "fresh", "Tươi", "vegetable", "g", listOf("g", "kg"), listOf("mushroom")),
        IngredientCatalogItem("dau-phong", "Đậu phộng", "roasted", "Rang", "nut", "g", listOf("g", "thia-canh"), listOf("peanut")),
        IngredientCatalogItem("ot-tuoi", "Ớt tươi", "raw", "Tươi", "aromatic", "qua", listOf("qua", "g")),
        IngredientCatalogItem("chanh", "Chanh", "raw", "Tươi", "aromatic", "qua", listOf("qua", "g")),
    )

    val byId: Map<String, IngredientCatalogItem> = items.associateBy { it.id }

    val quickAddIds: List<String> = listOf(
        "thit-ba-chi",
        "trung-ga",
        "ca-chua",
        "rau-muong",
        "rau-ngot",
        "hanh-la",
    )

    val basicSeasoningIds: List<String> = listOf(
        "nuoc-mam",
        "muoi",
        "duong",
        "dau-an",
        "tieu",
        "toi",
        "hanh-tim",
        "hanh-la",
    )
}
