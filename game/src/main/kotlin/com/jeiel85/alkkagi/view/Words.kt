package com.jeiel85.alkkagi.view

import com.jeiel85.alkkagi.core.Gear
import com.jeiel85.alkkagi.core.Goal
import com.jeiel85.alkkagi.core.Kind
import com.jeiel85.alkkagi.core.Place as Spot
import com.jeiel85.alkkagi.core.Stone
import com.jeiel85.alkkagi.core.Trick
import com.jeiel85.alkkagi.core.Watch

/** What things are called and what they do. */
object Words {
    fun goal(g: Goal) = when (g) {
        Goal.FELL_8, Goal.FELL_80 -> "물건 ${g.need}개 떨어뜨리기"; Goal.COMBO_2, Goal.COMBO_3, Goal.COMBO_4, Goal.COMBO_5 -> "한 번 튕겨 ${g.need}개 떨어뜨리기"; Goal.DESK_1 -> "첫 책상 비우기"; Goal.DESK_2, Goal.DESK_4, Goal.DESK_7, Goal.DESK_10, Goal.DESK_14, Goal.DESK_20 -> "한 판에 책상 ${g.need}개 비우기"
        Goal.AGAIN_3 -> "한 번 더 튕기기 ${g.need}번"; Goal.ROW_2, Goal.ROW_3 -> "한 번 더를 ${g.need}번 잇달아"; Goal.BANG_1 -> "책상 쾅 내리치기"; Goal.BANG_2 -> "책상 쾅으로 ${g.need}개 떨어뜨리기"
        Goal.ERASER_6 -> "지우개 ${g.need}개 떨어뜨리기"; Goal.TOMATO_6 -> "방울토마토 ${g.need}개 떨어뜨리기"; Goal.BATTERY_4 -> "동전 건전지 ${g.need}개 떨어뜨리기"; Goal.GARLIC_4 -> "마늘 ${g.need}통 쪼개기"; Goal.KINDS_12 -> "서로 다른 물건 ${g.need}가지 떨어뜨리기"
        Goal.SAFE_1 -> "알을 잃지 않고 책상 비우기"; Goal.SAFE_3 -> "한 판에 알 안 잃은 책상 ${g.need}개"; Goal.QUICK_1 -> "${Watch.FEW}번 안에 책상 비우기"; Goal.QUICK_3 -> "한 판에 ${Watch.FEW}번 안에 비운 책상 ${g.need}개"
        Goal.BOSS_1 -> "책상의 주인 떨어뜨리기"; Goal.SCORE_1500, Goal.SCORE_6000 -> "한 판에 ${commas(g.need)}점"
    }
    fun name(p: Spot) = when (p) { Spot.SCHOOL -> "교실 책상"; Spot.KITCHEN -> "부엌 도마"; Spot.TOOLS -> "작업대"; Spot.GRANNY -> "할머니 반닫이" }
    fun name(k: Kind) = when (k) {
        Kind.ERASER -> "지우개"; Kind.BUTTON -> "단추"; Kind.CAP -> "병뚜껑"; Kind.SHARPENER -> "연필깎이"; Kind.CLOCK -> "자명종"; Kind.GARLIC -> "마늘"; Kind.CLOVE -> "마늘쪽"; Kind.ICE -> "얼음"; Kind.TOMATO -> "방울토마토"; Kind.LID -> "냄비 뚜껑"; Kind.KETTLE -> "주전자"
        Kind.NUT -> "너트"; Kind.SPRING -> "용수철"; Kind.MAGNET -> "자석"; Kind.BATTERY -> "동전 건전지"; Kind.LOCK -> "자물쇠"; Kind.COIN -> "엽전"; Kind.PEBBLE -> "공깃돌"; Kind.YAKGWA -> "약과"; Kind.THIMBLE -> "골무"; Kind.IRON -> "숯다리미"
    }
    fun trait(k: Kind) = when (k) {
        Kind.ERASER -> "잘 미끄러지지 않아요"; Kind.BUTTON -> "가볍고 자주 덤벼요"; Kind.CAP -> "멀리 미끄러져요"; Kind.SHARPENER -> "무거워요"; Kind.CLOCK -> "울려서 알을 밀어내요"; Kind.GARLIC -> "세게 맞으면 세 쪽으로 갈라져요"; Kind.CLOVE -> "작고 빨라요"; Kind.ICE -> "건드리면 끝까지 미끄러져요"; Kind.TOMATO -> "데굴데굴 굴러요"; Kind.LID -> "크고 무거워요"; Kind.KETTLE -> "두 차례마다 들이받아요"
        Kind.NUT -> "작아도 묵직해요"; Kind.SPRING -> "닿는 것을 세게 튕겨 내요"; Kind.MAGNET -> "알을 끌어당겨요"; Kind.BATTERY -> "세게 맞으면 터져요"; Kind.LOCK -> "너트를 불러요"; Kind.COIN -> "잘 미끄러져요"; Kind.PEBBLE -> "떼로 다니고 차례마다 덤벼요"; Kind.YAKGWA -> "끈끈해서 알이 붙어요"; Kind.THIMBLE -> "가장 세게 덤벼요"; Kind.IRON -> "가장 무거워요"
    }
    fun name(t: Trick) = when (t) { Trick.HEAVY -> "묵직한 알"; Trick.OIL -> "양초 칠"; Trick.BIG -> "큰 알"; Trick.THUMB -> "센 엄지"; Trick.BAND -> "고무줄 울타리"; Trick.TWIN -> "그림자 알"; Trick.BLAST -> "화약 딱지"; Trick.DOMINO -> "도미노"; Trick.SPARK -> "정전기"; Trick.AGAIN -> "첫 수 공짜"; Trick.FIST -> "센 주먹"; Trick.CLIMB -> "기어오르기"; Trick.FREEZE -> "낮잠"; Trick.COIN -> "저금통" }
    fun effect(t: Trick) = when (t) {
        Trick.HEAVY -> "알이 무거워져 큰 물건도 밀어요"; Trick.OIL -> "알이 더 멀리 미끄러져요"; Trick.BIG -> "알이 커져 맞히기 쉬워요"; Trick.THUMB -> "더 세게 튕겨요"; Trick.BAND -> "떨어지려는 알을 한 번 튕겨 줘요"; Trick.TWIN -> "양옆으로 그림자 알이 함께 나가요"; Trick.BLAST -> "처음 부딪힌 곳이 펑 터져요"
        Trick.DOMINO -> "물건끼리 부딪히면 더 세게 밀려요"; Trick.SPARK -> "떨어진 물건이 가까운 것을 감전시켜요"; Trick.AGAIN -> "책상마다 첫 번째는 한 번 더 튕겨요"; Trick.FIST -> "책상 쾅이 세지고 빨리 차요"; Trick.CLIMB -> "떨어진 알이 책상마다 하나 돌아와요"; Trick.FREEZE -> "물건들이 한 차례 늦게 덤벼요"; Trick.COIN -> "동전을 더 받아요"
    }
    fun name(g: Gear) = when (g) { Gear.THUMB -> "엄지 골무"; Gear.POUCH -> "알 주머니"; Gear.FIST -> "털장갑"; Gear.EYE -> "돋보기"; Gear.PURSE -> "동전 지갑" }
    fun effect(g: Gear, n: Int) = when (g) { Gear.THUMB -> "튕기는 힘이 ${5 * n}% 세져요"; Gear.POUCH -> "알을 ${n}개 더 가지고 시작해요"; Gear.FIST -> "${2 * n}번 덜 맞혀도 책상 쾅이 차요"; Gear.EYE -> if (n >= 3) "내 알이 멈출 곳까지 보여요" else "맞은 물건이 갈 길이 더 길게 보여요"; Gear.PURSE -> "끝나고 받는 동전이 ${20 * n}% 늘어요" }
    fun name(s: Stone) = when (s) { Stone.GO -> "바둑알"; Stone.MARBLE -> "유리구슬"; Stone.RIVER -> "조약돌"; Stone.WALNUT -> "호두"; Stone.BUTTON -> "금단추"; Stone.JADE -> "옥 노리개" }
    fun effect(s: Stone) = s.trick?.let { "'${name(it)}'${if (last(name(it))) "을" else "를"} 가지고 시작해요" } ?: "처음부터 쓰던 알"
    /** Whether a word ends in a consonant. */
    private fun last(s: String) = s.last().let { it in '가'..'힣' && (it - '가') % 28 != 0 }
}
