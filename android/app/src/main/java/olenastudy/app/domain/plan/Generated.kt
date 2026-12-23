package olenastudy.app.domain.plan

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Questões de cálculo montadas na hora: os números mudam a cada semente, então não acabam nem se repetem, e a
 * resposta certa é calculada, não digitada. O nível (1 a 3) aumenta os números e o número de passos.
 */
object Generated {
    private fun money(value: Int) = "R$ $value"

    /** Junta a certa a duas erradas diferentes dela e entre si; erros comuns vêm primeiro, vizinhos completam. */
    private fun ask(text: String, right: Int, mistakes: List<Int>, why: String, unit: (Int) -> String = Int::toString): Question {
        val step = maxOf(1, right / 10)
        val wrong = (mistakes + listOf(right + step, right - step, right + 2 * step, right + 3 * step))
            .filter { it != right && it > 0 }.distinct().take(2)
        return Question(text, unit(right), wrong.map(unit), "Monte a conta antes de escolher.", why)
    }

    private fun Random.pick(vararg values: Int) = values[nextInt(values.size)]

    private val kinds: List<Pair<List<String>, Random.(Int) -> Question>> = listOf(
        listOf("Porcentagem") to { level ->
            val rate = pick(5, 10, 15, 20, 25, 30, 40)
            val base = nextInt(2, 10 * level + 3) * 20
            val part = base * rate / 100
            when (level) {
                1 -> ask("Quanto é $rate% de $base?", part, listOf(base - part, part * 2, rate), "$base vezes $rate dividido por 100 dá $part.")
                2 -> ask("Um produto de R$ $base teve desconto de $rate%. Quanto custa agora?", base - part, listOf(part, base + part, base - rate), "O desconto é $part, e $base menos $part dá ${base - part}.", ::money)
                else -> ask("Após aumento de $rate%, um item custa R$ ${base + part}. Qual era o preço?", base, listOf(base + part - rate, base - part, base + part - part / 2), "O preço novo é ${100 + rate}% do antigo, que era $base.", ::money)
            }
        },
        listOf("Regra de três", "Razão e proporção") to { level ->
            val unit = nextInt(2, 6 + 4 * level)
            val first = nextInt(2, 7)
            val second = first + nextInt(1, 4 + level)
            ask("$first cadernos custam R$ ${first * unit}. Quanto custam $second?", second * unit, listOf(first * unit + second, (second - first) * unit, (second + 1) * unit), "Cada um custa $unit, então $second custam ${second * unit}.", ::money)
        },
        listOf("Juros simples", "Juros simples e compostos") to { level ->
            val capital = nextInt(2, 8 + 6 * level) * 100
            val rate = pick(1, 2, 3, 5, 10)
            val months = nextInt(2, 4 + 3 * level)
            val interest = capital * rate * months / 100
            ask("R$ $capital a $rate% ao mês, juros simples, por $months meses. Qual é o juro?", interest, listOf(capital * rate / 100, capital + interest, interest * 2), "J = $capital x $rate% x $months = $interest.", ::money)
        },
        listOf("Juros compostos", "Matemática financeira") to { level ->
            val capital = nextInt(1, 3 + 2 * level) * 1000
            val rate = pick(10, 20)
            val once = capital + capital * rate / 100
            val twice = once + once * rate / 100
            ask("R$ $capital a $rate% ao mês, juros compostos, por 2 meses. Qual é o montante?", twice, listOf(capital + 2 * capital * rate / 100, once, capital * rate / 100), "Primeiro mês: $once. Segundo mês, sobre $once: $twice.", ::money)
        },
        listOf("Equações de 1º grau", "Equações e problemas", "Equações e sistemas") to { level ->
            val x = nextInt(2, 8 + 7 * level)
            val a = nextInt(2, 3 + 2 * level)
            val b = nextInt(1, 10 * level)
            ask("Se ${a}x + $b = ${a * x + b}, quanto vale x?", x, listOf(x + b, a * x, x + 1), "Tire $b dos dois lados e divida por $a.")
        },
        listOf("Áreas e volumes", "Perímetro e área", "Geometria plana") to { level ->
            val w = nextInt(3, 8 + 5 * level)
            val h = nextInt(2, 6 + 4 * level)
            if (level < 3) ask("Um retângulo mede $w m por $h m. Qual é a área, em m²?", w * h, listOf(2 * (w + h), w + h, w * h * 2), "Área é base vezes altura: $w x $h.")
            else {
                val d = nextInt(2, 9)
                ask("Uma caixa mede $w cm, $h cm e $d cm. Qual é o volume, em cm³?", w * h * d, listOf(w * h + d, 2 * (w * h + w * d + h * d), w * h), "Volume é $w x $h x $d.")
            }
        },
        listOf("Estatística: média, moda e mediana", "Estatística") to { level ->
            val middle = nextInt(5, 10 + 8 * level)
            val gap = nextInt(1, 2 + level)
            val jump = 3 * nextInt(1, 1 + level)
            val values = listOf(middle - gap, middle, middle + gap + jump)
            ask("Qual é a média de ${values.joinToString(", ")}?", values.sum() / 3, listOf(middle, values.sum(), gap + jump), "Some (${values.sum()}) e divida por 3.")
        },
        listOf("Progressões") to { level ->
            val first = nextInt(1, 10)
            val ratio = nextInt(2, 4 + 2 * level)
            val n = nextInt(5, 8 + 4 * level)
            ask("Numa PA com primeiro termo $first e razão $ratio, qual é o ${n}º termo?", first + (n - 1) * ratio, listOf(first + n * ratio, n * ratio, first * n), "Termo geral: $first + ${n - 1} x $ratio.")
        },
        listOf("Teorema de Pitágoras") to { level ->
            val k = nextInt(1, 10 + 3 * level)
            val (a, b, c) = listOf(Triple(3, 4, 5), Triple(5, 12, 13), Triple(8, 15, 17))[nextInt(level)]
            ask("Os catetos medem ${a * k} e ${b * k}. Quanto mede a hipotenusa?", c * k, listOf((a + b) * k, (b - a) * k + c * k, b * k + 1), "A soma dos quadrados dá ${c * k} ao quadrado.")
        },
        listOf("Potenciação e radiciação", "Potenciação") to { level ->
            val base = nextInt(2, 6 + level)
            val exponent = nextInt(2, 3 + level)
            val power = generateSequence(1) { it * base }.elementAt(exponent)
            ask("Quanto é $base elevado a $exponent?", power, listOf(base * exponent, power * base, power / base), "Multiplique $base por ele mesmo, $exponent vezes.")
        },
        listOf("Números inteiros", "Operações e frações", "Frações e decimais") to { level ->
            val a = nextInt(3, 10 * level + 5)
            val b = nextInt(2, 6 + 3 * level)
            val c = nextInt(2, 6 + 3 * level)
            ask("Quanto é $a + $b x $c?", a + b * c, listOf((a + b) * c, a + b + c, a * b + c), "A multiplicação vem antes: ${b * c}, depois some $a.")
        },
        listOf("Probabilidade") to { level ->
            val red = nextInt(1, 4 + level)
            val blue = nextInt(1, 6 + 2 * level)
            val total = red + blue
            Question("Uma urna tem $red bolas vermelhas e $blue azuis. Qual é a chance de sair vermelha?", "$red/$total",
                listOf("$red/$blue", "$blue/$total").distinct().let { if (it.size < 2 || "$red/$total" in it) listOf("$red/${total + 1}", "${red + 1}/$total") else it },
                "Casos favoráveis sobre o total.", "São $red favoráveis em $total bolas.")
        },
        listOf("Velocidade e aceleração", "Cinemática", "Movimento uniforme") to { level ->
            val hours = nextInt(2, 4 + level)
            val speed = nextInt(4, 10 + 2 * level) * 10
            ask("Um carro percorre ${speed * hours} km em $hours h. Qual é a velocidade média, em km/h?", speed, listOf(speed * hours, speed + 10, speed - 10), "${speed * hours} dividido por $hours.")
        },
        listOf("Movimento variado") to { level ->
            val start = nextInt(0, 5 * level)
            val a = nextInt(2, 4 + level)
            val t = nextInt(3, 6 + 2 * level)
            ask("Um móvel parte a $start m/s com aceleração de $a m/s². Qual é a velocidade após $t s, em m/s?", start + a * t, listOf(a * t + start * t, a + t + start, (start + a) * t), "v = $start + $a x $t.")
        },
        listOf("Leis de Newton", "Dinâmica", "Forças") to { level ->
            val mass = nextInt(2, 8 + 6 * level)
            val a = nextInt(2, 5 + level)
            if (level < 3) ask("Que força, em N, dá $a m/s² a um corpo de $mass kg?", mass * a, listOf(mass + a, mass * 10, mass * a * 2), "F = m x a = $mass x $a.")
            else ask("Uma força de ${mass * a} N age sobre $mass kg. Qual é a aceleração, em m/s²?", a, listOf(mass, mass * a - mass, a * 2), "a = F dividido por m.")
        },
        listOf("Circuitos elétricos", "Eletricidade") to { level ->
            val r = nextInt(2, 6 + 5 * level)
            val i = nextInt(2, 4 + level)
            ask("Um resistor de $r Ω é ligado a ${r * i} V. Qual é a corrente, em A?", i, listOf(r * i * r, r, r * i - r), "I = U dividido por R.")
        },
        listOf("Consumo de energia") to { level ->
            val kw = nextInt(1, 3 + level)
            val hours = nextInt(1, 4)
            val days = pick(10, 20, 30)
            ask("Um aparelho de $kw kW funciona $hours h por dia. Quantos kWh gasta em $days dias?", kw * hours * days, listOf(kw * days, hours * days, kw * hours), "$kw x $hours x $days.")
        },
        listOf("Ondas", "Ondulatória") to { level ->
            val length = nextInt(2, 5 + 2 * level)
            val frequency = nextInt(2, 10 * level + 5) * 5
            ask("Uma onda tem comprimento de $length m e frequência de $frequency Hz. Qual é a velocidade, em m/s?", length * frequency, listOf(frequency / length, length + frequency, length * frequency * 2), "v = $length x $frequency.")
        },
        listOf("Trabalho, energia e potência", "Trabalho e energia", "Energia") to { level ->
            val force = nextInt(2, 10 * level + 5) * 5
            val distance = nextInt(2, 6 + 3 * level)
            ask("Uma força de $force N desloca um corpo $distance m na sua direção. Qual é o trabalho, em J?", force * distance, listOf(force + distance, force / distance, force * distance * 2), "T = $force x $distance.")
        },
        listOf("Mol") to { level ->
            val (name, mass) = listOf("água" to 18, "gás carbônico" to 44, "amônia" to 17)[nextInt(level)]
            val mols = nextInt(2, 12 + 3 * level)
            ask("Quantos mols há em ${mols * mass} g de $name (massa molar $mass g/mol)?", mols, listOf(mass, mols * 2, mols + 1), "${mols * mass} dividido por $mass.")
        },
        listOf("Soluções") to { level ->
            val liters = nextInt(2, 4 + level)
            val perLiter = nextInt(2, 8 + 5 * level) * 5
            ask("${perLiter * liters} g de soluto em $liters L de solução dão quantos g/L?", perLiter, listOf(perLiter * liters, perLiter * liters * liters, liters), "Massa dividida pelo volume.")
        },
        listOf("Sistema binário") to { level ->
            val value = nextInt(3, (1 shl (3 + level)))
            ask("Quanto vale o binário ${value.toString(2)} em decimal?", value, listOf(value + 2, value - 1, value.toString(2).count { it == '1' }), "Some as potências de 2 onde há 1.")
        },
    )

    private val byName = kinds.flatMap { (names, make) -> names.map { it to make } }.toMap()

    val topics: Set<String> get() = byName.keys

    /** Uma questão do assunto [topic], ou nada se ele não é de cálculo. A mesma [seed] dá a mesma questão. */
    fun question(topic: String, level: Int, seed: Int): Question? =
        byName[topic]?.let { make -> Random(seed * 31 + topic.hashCode() + level).make(level.coerceIn(1, 3)) }

    /** Arredonda para não sobrar resto nas contas de média. */
    internal fun exact(value: Double) = value.roundToInt()
}
