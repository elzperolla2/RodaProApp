package com.example.ui.theme

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Design System RodaNorte — tokens de estrutura compartilhados por todas as
 * telas. A identidade continua sendo o azul-noturno (#0B1021 fundo /
 * #131A2E cards / #F5B800 ação); este arquivo apenas centraliza os números
 * que antes estavam espalhados (48, 50, 52, 34, 36 dp...).
 */
object RodaDimens {
    /** Espaçamento base (grid de 4). */
    val SpaceXS = 4.dp
    val SpaceS = 8.dp
    val SpaceM = 12.dp
    val SpaceL = 16.dp
    val SpaceXL = 20.dp
    val SpaceXXL = 24.dp

    /** Botão padrão: 48dp de altura (alvo de toque mínimo do Material). */
    val ButtonHeight = 48.dp

    /** Botão de ação principal/fixo no rodapé: 52dp. */
    val ButtonHeroHeight = 52.dp

    /** Altura mínima de linha tocável (lista/aba) — nunca abaixo de 48dp. */
    val TouchMinHeight = 48.dp

    /** Aba segmented: 40dp visíveis + área interativa ampliada pelo ripple. */
    val TabHeight = 40.dp

    /** Padding horizontal padrão de tela. */
    val ScreenHPadding = 16.dp

    /** Espaço extra no fim de listas que convivem com a barra inferior. */
    val ListBottomPadding = 96.dp
}

/** Garante área de toque de 48dp sem mudar o tamanho visual do conteúdo. */
fun Modifier.rodaMinTouchTarget(): Modifier = this.heightIn(min = RodaDimens.TouchMinHeight)

/** Cores únicas de campo de texto para o app inteiro (dark navy). */
@Composable
fun rodaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = MidnightBg,
    unfocusedContainerColor = MidnightBg,
    focusedBorderColor = RodaYellow,
    unfocusedBorderColor = BorderNavy,
    focusedLabelColor = RodaYellow,
    unfocusedLabelColor = TextMuted,
    cursorColor = RodaYellow
)
