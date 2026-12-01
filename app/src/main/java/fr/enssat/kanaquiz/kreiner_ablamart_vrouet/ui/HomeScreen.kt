package fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.quiz.UserGrade
import fr.enssat.kanaquiz.kreiner_ablamart_vrouet.ui.theme.KanaQuizTheme

/**
 * La page d'accueil : le grade de l'utilisateur et les deux activités de
 * l'application.
 *
 * Le sujet demande que le grade apparaisse ici et qu'un appui dessus mène à la
 * page de progression : c'est donc la carte principale de l'écran.
 *
 * @param grade le grade courant de l'utilisateur, `null` s'il n'a pas encore
 *   terminé de quiz.
 * @param onStartBattle appelé pour lancer une battle à deux joueurs sur ce téléphone.
 * @param onStartRemoteBattle appelé pour ouvrir le lobby de la battle en ligne.
 * @param onOpenProgress appelé quand on appuie sur le grade.
 */
@Composable
fun HomeScreen(
    grade: UserGrade?,
    onLearn: () -> Unit,
    onStartQuiz: () -> Unit,
    onStartBattle: () -> Unit,
    onStartRemoteBattle: () -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // État purement local : l'ouverture des crédits ne concerne personne d'autre.
    var showAbout by remember { mutableStateOf(false) }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    // Pas de barre d'application : l'en-tête passe derrière la barre d'état,
    // c'est lui qui gère l'encoche.
    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            HomeHeader(onAbout = { showAbout = true })

            Column(
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    // La carte du grade chevauche le bas de l'en-tête.
                    .offset(y = (-28).dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GradeCard(grade = grade, onClick = onOpenProgress)

                Text(
                    text = "ACTIVITÉS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    letterSpacing = 2.sp,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                )

                ActivityCard(
                    glyph = "問",
                    glyphColor = MaterialTheme.colorScheme.primaryContainer,
                    onGlyphColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    title = "Lancer un quiz",
                    description = "Dix questions, quatre réponses proposées. " +
                        "Vous choisissez le type de caractère, le sens de la " +
                        "question et la difficulté.",
                    onClick = onStartQuiz,
                )

                ActivityCard(
                    glyph = "戦",
                    glyphColor = MaterialTheme.colorScheme.secondaryContainer,
                    onGlyphColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Battle à deux",
                    description = "Le même quiz pour deux joueurs, chacun de son " +
                        "côté du téléphone. Le plus de bonnes réponses gagne ; " +
                        "rien n'est enregistré.",
                    onClick = onStartBattle,
                )

                ActivityCard(
                    glyph = "網",
                    glyphColor = MaterialTheme.colorScheme.secondaryContainer,
                    onGlyphColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    title = "Battle en ligne",
                    description = "Affrontez un joueur sur un autre téléphone : " +
                        "créez une room ou rejoignez-en une. Questions sur les kanji.",
                    onClick = onStartRemoteBattle,
                )

                ActivityCard(
                    glyph = "学",
                    glyphColor = MaterialTheme.colorScheme.tertiaryContainer,
                    onGlyphColor = MaterialTheme.colorScheme.onTertiaryContainer,
                    title = "Apprendre les caractères",
                    description = "Parcourez les caractères un par un, avec leur " +
                        "prononciation, leurs lectures et leur signification.",
                    onClick = onLearn,
                )
            }
        }
    }
}

/**
 * L'en-tête : un dégradé indigo avec le titre en japonais, et un grand kanji
 * en filigrane. Ses couleurs sont fixes (texte clair sur fond sombre) dans les
 * deux thèmes : c'est le « logo » de l'application.
 */
@Composable
private fun HomeHeader(onAbout: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(0xFF3A4D8F), Color(0xFF1B2547)),
                    start = Offset(0f, 0f),
                    end = Offset(900f, 900f),
                ),
            ),
    ) {
        // Le filigrane, volontairement coupé par le bord droit.
        Text(
            text = "字",
            fontSize = 220.sp,
            color = Color.White.copy(alpha = 0.07f),
            modifier = Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = 10.dp),
        )
        Column(
            modifier = Modifier
                .statusBarsPadding()
                .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "KanaQuiz",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
                TextButton(
                    onClick = onAbout,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color.White),
                ) { Text("À propos") }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = "かなクイズ",
                fontSize = 44.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Apprenez les hiragana, les katakana et les kanji, puis " +
                    "mesurez vos progrès.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.padding(end = 48.dp),
            )
        }
    }
}

/**
 * Le grade de l'utilisateur, mis en avant et cliquable comme le demande le
 * sujet.
 *
 * Tant qu'aucun quiz n'a été terminé, on affiche une invitation plutôt qu'un
 * grade à zéro : un apprenant qui démarre n'a pas « échoué ». La barre
 * d'avancement vers le grade suivant est ce qui rend la carte motivante — un
 * entier seul donnerait l'impression de stagner pendant plusieurs quiz.
 */
@Composable
private fun GradeCard(grade: UserGrade?, onClick: () -> Unit) {
    ElevatedCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Le grade dans un médaillon : le chiffre est la première chose lue.
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = grade?.level?.toString() ?: "–",
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondary,
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = grade?.label ?: "Votre grade",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (grade != null) {
                    LinearProgressIndicator(
                        progress = { grade.progressToNextLevel },
                        modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.secondaryContainer,
                        strokeCap = StrokeCap.Round,
                        gapSize = 0.dp,
                        drawStopIndicator = {},
                    )
                }
                Text(
                    text = if (grade == null) {
                        "Terminez un quiz pour obtenir votre premier grade."
                    } else {
                        "Appuyez pour voir votre progression."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Une activité proposée depuis l'accueil : un kanji évocateur dans une pastille
 * colorée, le titre, la description et un chevron qui dit « ça s'ouvre ».
 */
@Composable
private fun ActivityCard(
    glyph: String,
    glyphColor: Color,
    onGlyphColor: Color,
    title: String,
    description: String,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(glyphColor),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = glyph, fontSize = 30.sp, color = onGlyphColor)
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

@Preview(showBackground = true, name = "Accueil sans résultat")
@Composable
private fun HomeScreenEmptyPreview() {
    KanaQuizTheme {
        HomeScreen(
            grade = null,
            onLearn = {},
            onStartQuiz = {},
            onStartBattle = {},
            onStartRemoteBattle = {},
            onOpenProgress = {},
        )
    }
}

@Preview(showBackground = true, name = "Accueil avec grade")
@Composable
private fun HomeScreenGradedPreview() {
    KanaQuizTheme {
        HomeScreen(
            grade = UserGrade(value = 4.3, resultCount = 10),
            onLearn = {},
            onStartQuiz = {},
            onStartBattle = {},
            onStartRemoteBattle = {},
            onOpenProgress = {},
        )
    }
}
