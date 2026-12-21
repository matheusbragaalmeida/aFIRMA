"""Abre a conexão da instalação mesmo após recriar os metadados do Mathesar."""
from config.urls import urlpatterns as rotas
from django.contrib.auth.decorators import login_required
from django.shortcuts import get_object_or_404, redirect
from django.urls import path
from mathesar.models.base import Database
from conexao_firma import BANCO, HOST, PORTA


@login_required
def abrir_banco(request):
    banco = get_object_or_404(Database, name=BANCO, server__host=HOST, server__port=PORTA)
    return redirect(f"/db/{banco.pk}/")


urlpatterns = [path("firma/", abrir_banco), *rotas]
