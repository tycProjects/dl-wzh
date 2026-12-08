package com.tournament.user.data

data class User(val id: Int = 0, val username: String = "", val email: String = "", val phone: String = "", val ign: String? = null, val avatar_url: String? = null, val balance: String = "0.00")
data class AuthRes(val token: String = "", val user: User = User())
data class MeRes(val user: User = User())
data class Category(val id: Int = 0, val ckey: String = "", val title: String = "", val team_size: Int = 1, val image_url: String? = null, val open_count: Int = 0)
data class CategoriesRes(val categories: List<Category> = emptyList())
data class Tournament(
    val id: Int = 0, val code: Int = 0, val title: String = "", val entry_fee: String = "0", val prize_pool: String = "0",
    val max_slots: Int = 48, val start_time: String = "", val status: String = "open", val ckey: String = "", val category: String = "",
    val team_size: Int = 1, val joined: Int = 0
)
data class TournamentsRes(val tournaments: List<Tournament> = emptyList())
data class Slot(val slot_no: Int = 0, val name: String = "", val team: String? = null, val mine: Boolean = false)
data class Room(val room_id: String = "", val room_pass: String = "")
data class DetailRes(
    val tournament: Tournament = Tournament(), val rules: String? = null, val slots: List<Slot> = emptyList(),
    val already_joined: Boolean = false, val room: Room? = null, val result_screenshot: String? = null,
    val can_edit_names: Boolean = false, val max_slots_per_join: Int = 5
)
data class Entry(val slot: Int, val name: String)
data class JoinReq(val entries: List<Entry>, val teams: Map<String, String>)
data class JoinRes(val charged: String = "0", val balance: String = "0")
data class ResultRow(val slot_no: Int = 0, val ign: String = "", val position: Int = 0, val kills: Int = 0, val prize: String = "0", val username: String = "")
data class ResultsRes(val results: List<ResultRow> = emptyList())
data class MyMatch(val id: Int = 0, val code: Int = 0, val title: String = "", val entry_fee: String = "0", val start_time: String = "", val status: String = "", val category: String = "", val slots: String? = null, val room_id: String? = null, val room_pass: String? = null)
data class MyMatchesRes(val matches: List<MyMatch> = emptyList())
data class LeaderRow(val user_id: Int = 0, val name: String = "", val avatar_url: String? = null, val matches: Int = 0, val earnings: String = "0", val rank: Int = 0)
data class LeaderRes(val top: List<LeaderRow> = emptyList(), val me: LeaderRow? = null)
data class Tx(val id: Long = 0, val type: String = "", val amount: String = "0", val balance_after: String = "0", val note: String? = null, val created_at: String = "")
data class WalletRes(val balance: String = "0", val transactions: List<Tx> = emptyList())
data class DepositRow(val id: Int = 0, val method: String = "", val amount: String = "0", val trx_id: String = "", val status: String = "", val created_at: String = "")
data class DepositsRes(val deposits: List<DepositRow> = emptyList())
data class DepositReq(val method: String, val amount: String, val trx_id: String, val sender_number: String?)
data class DepositRes(val status: String = "pending")
data class WithdrawRow(val id: Int = 0, val method: String = "", val number: String = "", val amount: String = "0", val status: String = "", val note: String? = null, val created_at: String = "")
data class WithdrawalsRes(val withdrawals: List<WithdrawRow> = emptyList())
data class WithdrawReq(val method: String, val amount: String, val number: String)
data class Notif(val nid: String = "", val type: String = "", val title: String = "", val body: String = "", val image_url: String? = null, val link: String? = null, val created_at: String = "")
data class NotifsRes(val notifications: List<Notif> = emptyList())
data class Slider(val id: Int = 0, val image_url: String = "", val link: String? = null)
data class Social(val id: Int = 0, val name: String = "", val url: String = "", val icon: String? = null)
data class ShopItem(val id: Int = 0, val title: String = "", val image_url: String? = null, val price: String = "0", val description: String? = null)
data class ContentRes(val settings: Map<String, String> = emptyMap(), val sliders: List<Slider> = emptyList(), val social: List<Social> = emptyList(), val shop: List<ShopItem> = emptyList())
data class UpdateInfo(val version_code: Int = 0, val version_name: String = "", val url: String = "", val force_update: Int = 0, val notes: String? = null)
data class UpdateRes(val update: UpdateInfo? = null)
data class AvatarRes(val avatar_url: String = "")
data class Ok(val ok: Boolean = true, val message: String? = null)
