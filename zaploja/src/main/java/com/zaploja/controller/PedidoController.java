package com.zaploja.controller;

import com.zaploja.model.ItemPedido;
import com.zaploja.model.Pedido;
import com.zaploja.model.Produto;
import com.zaploja.repository.PedidoRepository;
import com.zaploja.repository.ProdutoRepository;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/pedidos")
@CrossOrigin(origins = "*")
public class PedidoController {

    private final PedidoRepository pedidoRepository;
    private final ProdutoRepository produtoRepository;

    // Troca pelo número do lojista com DDI + DDD (ex.: 5549999999999)
    private static final String TELEFONE_LOJISTA = "5549999999999";

    public PedidoController(PedidoRepository pedidoRepository, ProdutoRepository produtoRepository) {
        this.pedidoRepository = pedidoRepository;
        this.produtoRepository = produtoRepository;
    }

    public record ItemRequest(Long produtoId, Integer quantidade) {}

    public record PedidoRequest(
            String nomeCliente,
            String telefoneCliente,
            List<ItemRequest> itens
    ) {}

    @GetMapping
    public List<Pedido> listar() {
        return pedidoRepository.findAll();
    }

    @PostMapping
    public Map<String, Object> criar(@RequestBody PedidoRequest request) {
        Pedido pedido = new Pedido();
        pedido.setNomeCliente(request.nomeCliente());
        pedido.setTelefoneCliente(request.telefoneCliente());

        BigDecimal total = BigDecimal.ZERO;
        List<ItemPedido> itensSalvos = new ArrayList<>();
        StringBuilder resumoItens = new StringBuilder();

        if (request.itens() != null) {
            for (ItemRequest reqItem : request.itens()) {
                Produto produto = produtoRepository.findById(reqItem.produtoId())
                        .orElseThrow(() -> new RuntimeException("Produto não encontrado: " + reqItem.produtoId()));

                int qtd = (reqItem.quantidade() != null && reqItem.quantidade() > 0) ? reqItem.quantidade() : 1;
                BigDecimal precoUnitario = produto.getPreco() != null ? produto.getPreco() : BigDecimal.ZERO;
                BigDecimal subtotal = precoUnitario.multiply(BigDecimal.valueOf(qtd));

                ItemPedido item = new ItemPedido();
                item.setPedido(pedido);
                item.setProduto(produto);
                item.setQuantidade(qtd);
                item.setPrecoUnitario(precoUnitario);

                itensSalvos.add(item);
                total = total.add(subtotal);

                resumoItens.append("- ")
                        .append(qtd).append("x ")
                        .append(produto.getNome())
                        .append(" (R$ ").append(subtotal).append(")\n");
            }
        }

        pedido.setItens(itensSalvos);
        pedido.setTotal(total);

        Pedido salvo = pedidoRepository.save(pedido);

        String mensagem = "Olá! Gostaria de fazer o pedido #" + salvo.getId() + ":\n"
                + (salvo.getNomeCliente() != null ? "Cliente: " + salvo.getNomeCliente() + "\n" : "")
                + resumoItens
                + "Total: R$ " + salvo.getTotal();

        String linkWhatsapp = "https://wa.me/" + TELEFONE_LOJISTA + "?text="
                + URLEncoder.encode(mensagem, StandardCharsets.UTF_8);

        Map<String, Object> resposta = new LinkedHashMap<>();
        resposta.put("pedidoId", salvo.getId());
        resposta.put("status", salvo.getStatus());
        resposta.put("total", salvo.getTotal());
        resposta.put("mensagemWhatsapp", mensagem);
        resposta.put("linkWhatsapp", linkWhatsapp);
        return resposta;
    }
}